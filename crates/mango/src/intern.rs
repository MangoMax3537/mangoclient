//! Link a Minecraft account to a team-panel login (`intern.mangoclient.com`).
//!
//! The panel shows an 8-character code bound to one panel login and one
//! Minecraft account. The launcher reads what the code is for (`info`), and
//! only after the user agrees asks for a server id (`challenge`), proves the
//! account through Mojang's session server (the same check a server does at
//! join) and confirms (`confirm`). This module only talks to the panel: the
//! Mojang `join` call lives in `mango-auth`, and no Microsoft or Minecraft
//! token ever passes through here.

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
/// Environment variable for a local test panel (loopback origins only).
pub const ENV_BASE: &str = "MANGO_INTERN_URL";

#[derive(Debug, thiserror::Error, PartialEq, Eq)]
pub enum InternError {
    #[error("the code must be 8 letters and digits")]
    BadCode,
    #[error("this code is unknown or has expired")]
    CodeExpired,
    #[error("too many attempts, wait a moment")]
    RateLimited,
    #[error("too many tries for this code")]
    TooManyTries,
    #[error("this code is for another Minecraft account")]
    WrongAccount,
    #[error("Mojang could not confirm this account")]
    NotConfirmed,
    #[error("this panel login cannot link accounts")]
    LoginCannotLink,
    #[error("the team panel refused: {0}")]
    Forbidden(String),
    #[error("this account is already linked")]
    AlreadyLinked,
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
            Self::TooManyTries => "intern.too_many_tries",
            Self::WrongAccount => "intern.wrong_account",
            Self::NotConfirmed => "intern.not_confirmed",
            Self::LoginCannotLink => "intern.login_cannot_link",
            Self::Forbidden(_) => "intern.forbidden",
            Self::AlreadyLinked => "intern.already_linked",
            Self::BadRequest(_) => "intern.bad_request",
            Self::Server(_) => "intern.server",
            Self::BadResponse => "intern.bad_response",
            Self::Network => "intern.offline",
        }
    }
}

/// The code alphabet: `A-Z` without `O` and `I`, digits `2-9`.
fn code_char(b: u8) -> bool {
    (b.is_ascii_uppercase() && b != b'O' && b != b'I') || (b'2'..=b'9').contains(&b)
}

/// Uppercase, drop spaces and dashes; the rest must be exactly 8 characters
/// of the code alphabet.
pub fn normalize_code(raw: &str) -> Result<String, InternError> {
    let code: String = raw
        .chars()
        .filter(|c| !c.is_whitespace() && *c != '-')
        .map(|c| c.to_ascii_uppercase())
        .collect();
    if code.len() == CODE_LEN && code.bytes().all(code_char) {
        Ok(code)
    } else {
        Err(InternError::BadCode)
    }
}

/// The panel base and whether it is a local test panel: [`DEFAULT_BASE`]
/// unless `MANGO_INTERN_URL` names a loopback origin (any build).
pub fn base_from_env() -> (String, bool) {
    match std::env::var(ENV_BASE).ok().as_deref().and_then(dev_base) {
        Some(base) => (base, true),
        None => (DEFAULT_BASE.to_string(), false),
    }
}

/// A bare http(s) origin on `localhost`, `127.0.0.1` or `[::1]`, without
/// credentials, path, query or fragment. Every other host is refused.
pub fn dev_base(raw: &str) -> Option<String> {
    let value = raw.trim().trim_end_matches('/');
    let url = Url::parse(value).ok()?;
    let origin_only = url.username().is_empty()
        && url.password().is_none()
        && url.query().is_none()
        && url.fragment().is_none()
        && url.path() == "/";
    let loopback = matches!(url.host_str(), Some("localhost" | "127.0.0.1" | "[::1]"));
    (origin_only && loopback && matches!(url.scheme(), "http" | "https")).then(|| value.to_string())
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
pub struct CodeRequest<'a> {
    pub code: &'a str,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ConfirmRequest<'a> {
    pub code: &'a str,
    pub name: &'a str,
    pub server_id: &'a str,
}

/// What a code is for: the panel login and the Minecraft account.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LinkInfo {
    pub login: String,
    pub name: String,
    /// 32 lowercase hex digits, no dashes.
    pub uuid: String,
}

/// A finished link.
#[derive(Debug, Clone, PartialEq, Eq, Deserialize)]
pub struct Linked {
    pub login: String,
    pub name: String,
}

pub fn pending_url(base: &str) -> String {
    format!("{}/api/link/pending", base.trim_end_matches('/'))
}

pub fn info_url(base: &str) -> String {
    format!("{}/api/link/info", base.trim_end_matches('/'))
}

pub fn challenge_url(base: &str) -> String {
    format!("{}/api/link/challenge", base.trim_end_matches('/'))
}

pub fn confirm_url(base: &str) -> String {
    format!("{}/api/link/confirm", base.trim_end_matches('/'))
}

/// A uuid with or without dashes as 32 lowercase hex digits.
pub fn compact_uuid(raw: &str) -> Option<String> {
    let s = raw.replace('-', "").to_ascii_lowercase();
    (s.len() == 32 && s.bytes().all(|b| b.is_ascii_hexdigit())).then_some(s)
}

/// A Mojang server id is a (possibly negative) hex number; the panel sends
/// a short hex string. Anything else is refused before it reaches Mojang.
pub fn valid_server_id(id: &str) -> bool {
    let digits = id.strip_prefix('-').unwrap_or(id);
    !digits.is_empty() && digits.len() <= 64 && digits.bytes().all(|b| b.is_ascii_hexdigit())
}

/// A short, printable name from the panel (login or Minecraft name).
fn sane_name(v: Option<&Value>) -> Option<String> {
    let s = v?.as_str()?.trim();
    (!s.is_empty() && s.chars().count() <= 64 && !s.chars().any(char::is_control))
        .then(|| s.to_string())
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

/// One POST, no retries (challenge and confirm must not run twice). Returns
/// the status and the body parsed leniently (non-JSON becomes `null`).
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

/// Map a non-2xx answer of any of the three endpoints.
pub fn status_error(status: u16, body: &Value) -> InternError {
    let text = error_text(body);
    let lower = text.to_ascii_lowercase();
    match status {
        400 => InternError::BadRequest(text),
        403 if lower.contains("another minecraft account") => InternError::WrongAccount,
        403 if lower.contains("mojang") => InternError::NotConfirmed,
        403 if lower.contains("cannot link") => InternError::LoginCannotLink,
        403 => InternError::Forbidden(text),
        404 | 410 => InternError::CodeExpired,
        409 => InternError::AlreadyLinked,
        429 if lower.contains("too many tries") => InternError::TooManyTries,
        429 => InternError::RateLimited,
        other => InternError::Server(other),
    }
}

/// Step 1: what is this code for? Changes nothing on the panel.
pub async fn info(base: &str, code: &str) -> Result<LinkInfo, InternError> {
    let (status, body) = post(&info_url(base), &CodeRequest { code }).await?;
    if status != 200 {
        return Err(status_error(status, &body));
    }
    let login = sane_name(body.get("login")).ok_or(InternError::BadResponse)?;
    let name = sane_name(body.get("name")).ok_or(InternError::BadResponse)?;
    let uuid = body
        .get("uuid")
        .and_then(Value::as_str)
        .and_then(compact_uuid)
        .ok_or(InternError::BadResponse)?;
    Ok(LinkInfo { login, name, uuid })
}

#[derive(Serialize)]
struct UuidRequest<'a> {
    uuid: &'a str,
}

/// Whether the panel is waiting to link this account right now (the panel
/// answers yes or no, nothing else). Any failure counts as no.
pub async fn pending(base: &str, uuid: &str) -> bool {
    match post(&pending_url(base), &UuidRequest { uuid }).await {
        Ok((200, body)) => body
            .get("pending")
            .and_then(Value::as_bool)
            .unwrap_or(false),
        _ => false,
    }
}

/// Step 2 (after the user agreed): the server id to join with.
pub async fn challenge(base: &str, code: &str) -> Result<String, InternError> {
    let (status, body) = post(&challenge_url(base), &CodeRequest { code }).await?;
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

/// Step 3 (after the Mojang join): link the account to the panel login.
pub async fn confirm(
    base: &str,
    code: &str,
    name: &str,
    server_id: &str,
) -> Result<Linked, InternError> {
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
    Ok(Linked {
        login: sane_name(body.get("login")).ok_or(InternError::BadResponse)?,
        name: sane_name(body.get("name")).ok_or(InternError::BadResponse)?,
    })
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
            "K7QF-M2XO",
            "K7QF-M2XI",
            "k7qf-m2xi",
            "K7QF_M2XA",
            "K7QF-M2XÄ",
            "K7QF/M2XA",
        ] {
            assert_eq!(normalize_code(bad), Err(InternError::BadCode), "{bad}");
        }
    }

    #[test]
    fn request_bodies_match_the_protocol() {
        let c = serde_json::to_value(CodeRequest { code: "K7QFM2XA" }).unwrap();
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
            info_url("https://intern.mangoclient.com/"),
            "https://intern.mangoclient.com/api/link/info"
        );
        assert_eq!(
            challenge_url(DEFAULT_BASE),
            "https://intern.mangoclient.com/api/link/challenge"
        );
        assert_eq!(
            confirm_url(DEFAULT_BASE),
            "https://intern.mangoclient.com/api/link/confirm"
        );
    }

    #[test]
    fn server_ids_uuids_and_dev_bases() {
        assert!(valid_server_id("0123abcdef"));
        assert!(valid_server_id("-7c3f"));
        for bad in ["", "-", "xyz", "12 34", &"a".repeat(65)] {
            assert!(!valid_server_id(bad), "{bad}");
        }
        assert_eq!(
            compact_uuid("01234567-89AB-cdef-0123-456789abcdef").as_deref(),
            Some("0123456789abcdef0123456789abcdef")
        );
        assert_eq!(compact_uuid("0123"), None);
        for (raw, want) in [
            ("http://127.0.0.1:8455/", "http://127.0.0.1:8455"),
            ("http://localhost:8455", "http://localhost:8455"),
            ("https://localhost", "https://localhost"),
            ("http://[::1]:8455", "http://[::1]:8455"),
        ] {
            assert_eq!(dev_base(raw).as_deref(), Some(want), "{raw}");
        }
        for bad in [
            "ftp://127.0.0.1",
            "http://127.0.0.1/api",
            "http://u:p@127.0.0.1",
            "https://intern.mangoclient.com",
            "https://evil.example",
            "http://127.0.0.2:8455",
            "http://localhost.evil.example",
            "x",
            "",
        ] {
            assert_eq!(dev_base(bad), None, "{bad}");
        }
    }

    #[test]
    fn status_mapping() {
        let e = |s: &str| json!({ "error": s });
        assert_eq!(
            status_error(404, &e("code unknown or expired")),
            InternError::CodeExpired
        );
        assert_eq!(status_error(429, &Value::Null), InternError::RateLimited);
        assert_eq!(
            status_error(
                429,
                &e("too many tries for this code; make a new one in the panel")
            ),
            InternError::TooManyTries
        );
        assert_eq!(
            status_error(403, &e("this code is for another Minecraft account")),
            InternError::WrongAccount
        );
        assert_eq!(
            status_error(403, &e("Mojang could not confirm this account")),
            InternError::NotConfirmed
        );
        assert_eq!(
            status_error(403, &e("this panel login cannot link accounts")),
            InternError::LoginCannotLink
        );
        assert_eq!(
            status_error(403, &e("nope")),
            InternError::Forbidden("nope".into())
        );
        assert_eq!(status_error(409, &e("x")), InternError::AlreadyLinked);
        assert_eq!(
            status_error(400, &e("nope")),
            InternError::BadRequest("nope".into())
        );
        assert_eq!(status_error(502, &Value::Null), InternError::Server(502));
        assert_eq!(InternError::WrongAccount.code(), "intern.wrong_account");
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
    async fn info_challenge_and_confirm_over_http() {
        let (base, mut rx) = mock(
            200,
            r#"{"login":"max","name":"MaxMC","uuid":"0123456789ABCDEF0123456789abcdef","expires":"2026-12-15T22:00:00Z"}"#,
        )
        .await;
        assert_eq!(
            info(&base, "K7QFM2XA").await.unwrap(),
            LinkInfo {
                login: "max".into(),
                name: "MaxMC".into(),
                uuid: "0123456789abcdef0123456789abcdef".into()
            }
        );
        let (line, body) = rx.recv().await.unwrap();
        assert!(line.starts_with("POST /api/link/info "));
        assert_eq!(
            serde_json::from_str::<Value>(&body).unwrap(),
            json!({"code": "K7QFM2XA"})
        );
        let (base, _rx) = mock(200, r#"{"login":"max","name":"MaxMC","uuid":"nope"}"#).await;
        assert_eq!(info(&base, "K7QFM2XA").await, Err(InternError::BadResponse));

        let (base, mut rx) = mock(200, r#"{"serverId":"9f3a"}"#).await;
        assert_eq!(challenge(&base, "K7QFM2XA").await.unwrap(), "9f3a");
        let (line, body) = rx.recv().await.unwrap();
        assert!(line.starts_with("POST /api/link/challenge "));
        assert_eq!(
            serde_json::from_str::<Value>(&body).unwrap(),
            json!({"code": "K7QFM2XA"})
        );

        let (base, mut rx) = mock(200, r#"{"ok":true,"login":"max","name":"MaxMC"}"#).await;
        let ok = confirm(&base, "K7QFM2XA", "MaxMC", "9f3a").await.unwrap();
        assert_eq!(
            ok,
            Linked {
                login: "max".into(),
                name: "MaxMC".into()
            }
        );
        let (line, body) = rx.recv().await.unwrap();
        assert!(line.starts_with("POST /api/link/confirm "));
        assert_eq!(
            serde_json::from_str::<Value>(&body).unwrap(),
            json!({"code": "K7QFM2XA", "name": "MaxMC", "serverId": "9f3a"})
        );

        let (base, _rx) = mock(404, r#"{"error":"code unknown or expired"}"#).await;
        assert_eq!(info(&base, "K7QFM2XA").await, Err(InternError::CodeExpired));
        let (base, _rx) = mock(
            429,
            r#"{"error":"too many tries for this code; make a new one in the panel"}"#,
        )
        .await;
        assert_eq!(
            challenge(&base, "K7QFM2XA").await,
            Err(InternError::TooManyTries)
        );
        let (base, _rx) = mock(200, r#"{"serverId":"not hex!"}"#).await;
        assert_eq!(
            challenge(&base, "K7QFM2XA").await,
            Err(InternError::BadResponse)
        );
        let (base, _rx) = mock(
            403,
            r#"{"error":"this code is for another Minecraft account"}"#,
        )
        .await;
        assert_eq!(
            confirm(&base, "K7QFM2XA", "Steve", "9f3a").await,
            Err(InternError::WrongAccount)
        );
        let (base, _rx) = mock(409, r#"{"error":"already linked"}"#).await;
        assert_eq!(
            confirm(&base, "K7QFM2XA", "Steve", "9f3a").await,
            Err(InternError::AlreadyLinked)
        );
        assert_eq!(
            challenge("http://127.0.0.1:1", "K7QFM2XA").await,
            Err(InternError::Network)
        );
    }
}
