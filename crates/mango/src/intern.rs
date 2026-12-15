//! Device sign-in to the team panel (`intern.mangoclient.com`).
//!
//! The browser shows an 8-character code; the launcher sends it here, proves
//! its Minecraft account through Mojang's session server (the same check a
//! server does at join) and confirms. This module only talks to the panel:
//! the Mojang `join` call lives in `mango-auth`, and no Microsoft or
//! Minecraft token ever passes through here.

use std::sync::OnceLock;
use std::time::Duration;

use serde::{Deserialize, Serialize};
use serde_json::Value;
use url::Url;

pub const DEFAULT_BASE: &str = "https://intern.mangoclient.com";
/// Public team list (`{"ranks":{"owner":[{name,uuid}],...}}`).
pub const RANKS_URL: &str = "https://stats.mangoclient.com/v1/ranks";
pub const TIMEOUT: Duration = Duration::from_secs(10);
pub const CODE_LEN: usize = 8;

#[derive(Debug, thiserror::Error, PartialEq, Eq)]
pub enum InternError {
    #[error("the code must be 8 letters and digits")]
    BadCode,
    #[error("this code is unknown or has expired")]
    CodeExpired,
    #[error("too many attempts, wait a moment")]
    RateLimited,
    #[error("this account is not on the team: {0}")]
    NotTeam(String),
    #[error("the team panel rejected the request: {0}")]
    BadRequest(String),
    #[error("the team panel answered with HTTP {0}")]
    Server(u16),
    #[error("the team panel sent an unexpected answer")]
    BadResponse,
    #[error("the team panel cannot be reached")]
    Network,
}

impl InternError {
    /// Stable code for the UI layer.
    pub fn code(&self) -> &'static str {
        match self {
            Self::BadCode => "intern.bad_code",
            Self::CodeExpired => "intern.code_expired",
            Self::RateLimited => "intern.rate_limited",
            Self::NotTeam(_) => "intern.not_team",
            Self::BadRequest(_) => "intern.bad_request",
            Self::Server(_) => "intern.server",
            Self::BadResponse => "intern.bad_response",
            Self::Network => "intern.offline",
        }
    }
}

/// Uppercase, drop spaces and dashes; the rest must be exactly 8 characters
/// of `A-Z` and `2-9`.
pub fn normalize_code(raw: &str) -> Result<String, InternError> {
    let code: String = raw
        .chars()
        .filter(|c| !c.is_whitespace() && *c != '-')
        .map(|c| c.to_ascii_uppercase())
        .collect();
    let ok = code.len() == CODE_LEN
        && code
            .bytes()
            .all(|b| b.is_ascii_uppercase() || (b'2'..=b'9').contains(&b));
    if ok {
        Ok(code)
    } else {
        Err(InternError::BadCode)
    }
}

/// The panel base: always [`DEFAULT_BASE`] in release builds. Debug builds
/// accept `MANGO_INTERN_URL` (an http or https origin, e.g.
/// `http://127.0.0.1:8787`) for local testing.
pub fn base_from_env() -> String {
    if cfg!(debug_assertions) {
        if let Ok(raw) = std::env::var("MANGO_INTERN_URL") {
            if let Some(base) = dev_base(&raw) {
                return base;
            }
        }
    }
    DEFAULT_BASE.to_string()
}

/// A bare http(s) origin without credentials, path, query or fragment.
pub fn dev_base(raw: &str) -> Option<String> {
    let value = raw.trim().trim_end_matches('/');
    let url = Url::parse(value).ok()?;
    let origin_only = url.username().is_empty()
        && url.password().is_none()
        && url.query().is_none()
        && url.fragment().is_none()
        && url.path() == "/"
        && url.host_str().is_some();
    (origin_only && matches!(url.scheme(), "http" | "https")).then(|| value.to_string())
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct ChallengeRequest<'a> {
    pub code: &'a str,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ConfirmRequest<'a> {
    pub code: &'a str,
    pub name: &'a str,
    pub server_id: &'a str,
}

#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
pub struct Confirmed {
    pub name: String,
    pub role: String,
}

pub fn challenge_url(base: &str) -> String {
    format!("{}/api/device/challenge", base.trim_end_matches('/'))
}

pub fn confirm_url(base: &str) -> String {
    format!("{}/api/device/confirm", base.trim_end_matches('/'))
}

/// A Mojang server id is a (possibly negative) hex number; the panel sends
/// a short hex string. Anything else is refused before it reaches Mojang.
pub fn valid_server_id(id: &str) -> bool {
    let digits = id.strip_prefix('-').unwrap_or(id);
    !digits.is_empty() && digits.len() <= 64 && digits.bytes().all(|b| b.is_ascii_hexdigit())
}

fn client() -> Result<&'static reqwest::Client, InternError> {
    static CLIENT: OnceLock<Option<reqwest::Client>> = OnceLock::new();
    CLIENT
        .get_or_init(|| {
            reqwest::Client::builder()
                .user_agent(mango_net::UA)
                .timeout(TIMEOUT)
                .connect_timeout(Duration::from_secs(5))
                // The panel never redirects; a redirect would resend the body elsewhere.
                .redirect(reqwest::redirect::Policy::none())
                .build()
                .ok()
        })
        .as_ref()
        .ok_or(InternError::Network)
}

/// One POST, no retries (the confirm step must not run twice). Returns the
/// status and the body parsed leniently (non-JSON becomes `null`).
async fn post<B: Serialize>(url: &str, body: &B) -> Result<(u16, Value), InternError> {
    let res = client()?
        .post(url)
        .header("Accept", "application/json")
        .json(body)
        .send()
        .await
        .map_err(|_| InternError::Network)?;
    let status = res.status().as_u16();
    let bytes = res.bytes().await.map_err(|_| InternError::Network)?;
    Ok((
        status,
        serde_json::from_slice(&bytes).unwrap_or(Value::Null),
    ))
}

fn error_text(body: &Value) -> String {
    body.get("error")
        .and_then(Value::as_str)
        .map(|s| s.chars().take(200).collect())
        .unwrap_or_default()
}

/// Map a non-2xx answer of either endpoint.
fn status_error(status: u16, body: &Value) -> InternError {
    match status {
        400 => InternError::BadRequest(error_text(body)),
        403 => InternError::NotTeam(error_text(body)),
        404 | 410 => InternError::CodeExpired,
        429 => InternError::RateLimited,
        other => InternError::Server(other),
    }
}

/// Step 1: exchange the code for the server id to join with.
pub async fn challenge(base: &str, code: &str) -> Result<String, InternError> {
    let (status, body) = post(&challenge_url(base), &ChallengeRequest { code }).await?;
    if status != 200 {
        return Err(status_error(status, &body));
    }
    let id = body
        .get("serverId")
        .and_then(Value::as_str)
        .ok_or(InternError::BadResponse)?;
    if !valid_server_id(id) {
        return Err(InternError::BadResponse);
    }
    Ok(id.to_string())
}

/// Step 3 (after the Mojang join): let the browser in.
pub async fn confirm(
    base: &str,
    code: &str,
    name: &str,
    server_id: &str,
) -> Result<Confirmed, InternError> {
    let req = ConfirmRequest {
        code,
        name,
        server_id,
    };
    let (status, body) = post(&confirm_url(base), &req).await?;
    if status != 200 {
        return Err(status_error(status, &body));
    }
    if body.get("ok").and_then(Value::as_bool) != Some(true) {
        return Err(InternError::BadResponse);
    }
    serde_json::from_value(body).map_err(|_| InternError::BadResponse)
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::json;
    use tokio::io::{AsyncReadExt, AsyncWriteExt};
    use tokio::net::TcpListener;

    #[test]
    fn code_normalisation() {
        for (raw, want) in [
            ("K7QF-M2XA", "K7QFM2XA"),
            ("k7qf-m2xa", "K7QFM2XA"),
            (" K7QF M2XA ", "K7QFM2XA"),
            ("K7QFM2XA", "K7QFM2XA"),
            ("k-7-q-f-m-2-x-a", "K7QFM2XA"),
        ] {
            assert_eq!(normalize_code(raw).unwrap(), want, "{raw}");
        }
        for bad in [
            "",
            "K7QF-M2X",
            "K7QF-M2XAB",
            "K7QF-M2X0",
            "K7QF-M2X1",
            "K7QF_M2XA",
            "K7QF-M2XÄ",
            "K7QF/M2XA",
        ] {
            assert_eq!(normalize_code(bad), Err(InternError::BadCode), "{bad}");
        }
    }

    #[test]
    fn request_bodies_match_the_protocol() {
        let c = serde_json::to_value(ChallengeRequest { code: "K7QFM2XA" }).unwrap();
        assert_eq!(c, json!({"code": "K7QFM2XA"}));
        let c = serde_json::to_value(ConfirmRequest {
            code: "K7QFM2XA",
            name: "Steve",
            server_id: "abc123",
        })
        .unwrap();
        assert_eq!(
            c,
            json!({"code": "K7QFM2XA", "name": "Steve", "serverId": "abc123"})
        );
        assert_eq!(
            challenge_url("https://intern.mangoclient.com/"),
            "https://intern.mangoclient.com/api/device/challenge"
        );
        assert_eq!(
            confirm_url(DEFAULT_BASE),
            "https://intern.mangoclient.com/api/device/confirm"
        );
    }

    #[test]
    fn server_ids_and_dev_bases() {
        assert!(valid_server_id("0123abcdef"));
        assert!(valid_server_id("-7c3f"));
        for bad in ["", "-", "xyz", "12 34", &"a".repeat(65)] {
            assert!(!valid_server_id(bad), "{bad}");
        }
        assert_eq!(
            dev_base("http://127.0.0.1:8787/").as_deref(),
            Some("http://127.0.0.1:8787")
        );
        for bad in [
            "ftp://x",
            "http://127.0.0.1/api",
            "https://u:p@x.com",
            "x",
            "",
        ] {
            assert_eq!(dev_base(bad), None, "{bad}");
        }
    }

    #[test]
    fn status_mapping() {
        let body = json!({"error": "nope"});
        assert_eq!(status_error(404, &body), InternError::CodeExpired);
        assert_eq!(status_error(429, &body), InternError::RateLimited);
        assert_eq!(
            status_error(403, &body),
            InternError::NotTeam("nope".into())
        );
        assert_eq!(
            status_error(400, &body),
            InternError::BadRequest("nope".into())
        );
        assert_eq!(status_error(502, &Value::Null), InternError::Server(502));
        assert_eq!(
            InternError::NotTeam(String::new()).code(),
            "intern.not_team"
        );
    }

    /// Answers every request with `(status, body)` and reports the request
    /// line and body.
    async fn mock(
        status: u16,
        body: &'static str,
    ) -> (
        String,
        tokio::sync::mpsc::UnboundedReceiver<(String, String)>,
    ) {
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let base = format!("http://{}", listener.local_addr().unwrap());
        let (tx, rx) = tokio::sync::mpsc::unbounded_channel();
        tokio::spawn(async move {
            while let Ok((mut sock, _)) = listener.accept().await {
                let tx = tx.clone();
                tokio::spawn(async move {
                    let mut buf = Vec::new();
                    let mut chunk = [0u8; 1024];
                    loop {
                        let Ok(n) = sock.read(&mut chunk).await else {
                            return;
                        };
                        if n == 0 {
                            return;
                        }
                        buf.extend_from_slice(&chunk[..n]);
                        let text = String::from_utf8_lossy(&buf).to_string();
                        let Some(pos) = text.find("\r\n\r\n") else {
                            continue;
                        };
                        let len = text[..pos]
                            .to_ascii_lowercase()
                            .lines()
                            .find_map(|l| {
                                l.strip_prefix("content-length:")
                                    .map(|v| v.trim().to_string())
                            })
                            .and_then(|v| v.parse::<usize>().ok())
                            .unwrap_or(0);
                        if buf.len() >= pos + 4 + len {
                            let line = text.lines().next().unwrap_or("").to_string();
                            let _ = tx.send((line, text[pos + 4..].to_string()));
                            let out = format!(
                                "HTTP/1.1 {status} X\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{body}",
                                body.len()
                            );
                            let _ = sock.write_all(out.as_bytes()).await;
                            return;
                        }
                    }
                });
            }
        });
        (base, rx)
    }

    #[tokio::test]
    async fn challenge_and_confirm_over_http() {
        let (base, mut rx) = mock(200, r#"{"serverId":"9f3a"}"#).await;
        assert_eq!(challenge(&base, "K7QFM2XA").await.unwrap(), "9f3a");
        let (line, body) = rx.recv().await.unwrap();
        assert!(line.starts_with("POST /api/device/challenge "));
        assert_eq!(
            serde_json::from_str::<Value>(&body).unwrap(),
            json!({"code": "K7QFM2XA"})
        );

        let (base, mut rx) = mock(200, r#"{"ok":true,"name":"Steve","role":"owner"}"#).await;
        let ok = confirm(&base, "K7QFM2XA", "Steve", "9f3a").await.unwrap();
        assert_eq!(
            ok,
            Confirmed {
                name: "Steve".into(),
                role: "owner".into()
            }
        );
        let (line, body) = rx.recv().await.unwrap();
        assert!(line.starts_with("POST /api/device/confirm "));
        assert_eq!(
            serde_json::from_str::<Value>(&body).unwrap(),
            json!({"code": "K7QFM2XA", "name": "Steve", "serverId": "9f3a"})
        );

        let (base, _rx) = mock(404, r#"{"error":"expired"}"#).await;
        assert_eq!(
            challenge(&base, "K7QFM2XA").await,
            Err(InternError::CodeExpired)
        );
        let (base, _rx) = mock(200, r#"{"serverId":"not hex!"}"#).await;
        assert_eq!(
            challenge(&base, "K7QFM2XA").await,
            Err(InternError::BadResponse)
        );
        let (base, _rx) = mock(403, r#"{"error":"not on the team"}"#).await;
        assert_eq!(
            confirm(&base, "K7QFM2XA", "Steve", "9f3a").await,
            Err(InternError::NotTeam("not on the team".into()))
        );
        assert_eq!(
            challenge("http://127.0.0.1:1", "K7QFM2XA").await,
            Err(InternError::Network)
        );
    }
}
