//! "Sign in to the team panel": the browser login of `intern.mangoclient.com`
//! shows a short code; the launcher proves which Minecraft account it holds
//! (Mojang `session/minecraft/join`, the same check a server does at join)
//! and confirms the code, so the browser is let in.
//!
//! The access token comes from the launch path (`launch_credentials`: memory
//! only, refreshed when about to expire) and only ever goes to Mojang's
//! session server. Nothing here logs the token or the code.

use crate::error::{AppError, Res};
use crate::service::AppService;
use mango_auth::AuthError;
use mango_mango::intern::{self, InternError};
use serde::Serialize;
use serde_json::Value;
use std::time::Duration;
use ts_rs::TS;

/// Whether the team-panel sign-in is offered for the selected account.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "camelCase")]
pub struct TeamPanelStatus {
    /// Show the section: the account is on the team, or the team list could
    /// not be read (then the panel itself decides).
    pub show: bool,
    /// `owner` / `support` when the team list says so; `null` otherwise.
    pub rank: Option<String>,
}

/// A confirmed sign-in: the browser is now let in as `name`.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "camelCase")]
pub struct TeamPanelSignIn {
    pub name: String,
    pub role: String,
}

impl From<InternError> for AppError {
    fn from(e: InternError) -> Self {
        AppError::new(e.code(), e.to_string())
    }
}

const TEAM_RANKS: [&str; 3] = ["owner", "engineer", "support"];

fn is_token_rejected(e: &AuthError) -> bool {
    matches!(
        e,
        AuthError::Http {
            status: 401 | 403,
            ..
        }
    )
}

fn join_error(e: AuthError) -> AppError {
    match e {
        AuthError::Http {
            status, message, ..
        } => AppError::new(
            "intern.join_failed",
            format!("Mojang refused the check (HTTP {status}): {message}"),
        ),
        other => other.into(),
    }
}

impl AppService {
    /// Whether to show the team-panel sign-in for the selected account.
    pub async fn intern_status(&self) -> Res<TeamPanelStatus> {
        let inner = &self.inner;
        let Some(uuid) = inner.with_store(|s| s.selected_account().map(|a| a.uuid.clone())) else {
            return Ok(TeamPanelStatus {
                show: false,
                rank: None,
            });
        };
        let key = uuid.replace('-', "").to_ascii_lowercase();
        let fetch = mango_net::FetchOptions {
            retries: inner.opts.fetch.retries.min(1),
            timeout: Duration::from_secs(8),
            ..inner.opts.fetch.clone()
        };
        match mango_net::get_json::<Value>(&inner.opts.team_ranks_url, &fetch).await {
            Ok(v) => {
                let ranks = v.get("ranks").cloned().unwrap_or(Value::Null);
                let rank = crate::cosmetics::rank_in(&ranks, &key)
                    .filter(|r| TEAM_RANKS.contains(&r.as_str()));
                Ok(TeamPanelStatus {
                    show: rank.is_some(),
                    rank,
                })
            }
            Err(e) => {
                tracing::debug!("team list not readable: {}", e.code());
                Ok(TeamPanelStatus {
                    show: true,
                    rank: None,
                })
            }
        }
    }

    /// Confirm a team-panel sign-in code with the selected account.
    pub async fn intern_confirm_code(&self, code: String) -> Res<TeamPanelSignIn> {
        let code = intern::normalize_code(&code)?;
        let inner = &self.inner;
        let account = inner
            .with_store(|s| s.selected_account().cloned())
            .ok_or_else(|| {
                AppError::new("no_account", "No account selected; add an account first")
            })?;
        if account.kind != mango_core::AccountType::Microsoft {
            return Err(AppError::new(
                "intern.offline_account",
                "Offline accounts cannot sign in to the team panel",
            ));
        }
        // The same fresh credentials a launch uses (refreshed if needed).
        let creds = self.launch_credentials(&account.uuid).await?;
        if creds.offline {
            return Err(AppError::new(
                "intern.offline_account",
                "Offline accounts cannot sign in to the team panel",
            ));
        }
        let base = inner.opts.intern_base.clone();
        let server_id = intern::challenge(&base, &code).await?;
        let ep = inner.opts.auth_endpoints.clone();
        let name = match mango_auth::join_server(&ep, creds.access_token(), &creds.uuid, &server_id)
            .await
        {
            Ok(()) => creds.name.clone(),
            Err(e) if is_token_rejected(&e) => {
                // A revoked token: refresh once and try again.
                drop(creds);
                let again = self.refresh_session(&account.uuid, true).await?;
                mango_auth::join_server(&ep, &again.access_token, &again.uuid, &server_id)
                    .await
                    .map_err(join_error)?;
                again.name.clone()
            }
            Err(e) => return Err(join_error(e)),
        };
        let ok = intern::confirm(&base, &code, &name, &server_id).await?;
        tracing::info!("team panel sign-in confirmed ({})", ok.role);
        Ok(TeamPanelSignIn {
            name: ok.name,
            role: ok.role,
        })
    }
}
