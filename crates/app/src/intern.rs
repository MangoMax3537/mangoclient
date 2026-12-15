//! "Link this Minecraft account to your team panel login": the team panel
//! (`intern.mangoclient.com`) shows a short code bound to one panel login and
//! one Minecraft account. The launcher shows what the code is for
//! (`intern_link_info`), and only when the user agrees proves the selected
//! account (Mojang `session/minecraft/join`, the same check a server does at
//! join) and confirms the link (`intern_link_confirm`).
//!
//! The access token comes from the launch path (`launch_credentials`: memory
//! only, refreshed when about to expire) and only ever goes to Mojang's
//! session server. Nothing here logs the token or the code.

use crate::error::{AppError, Res};
use crate::service::AppService;
use mango_auth::AuthError;
use mango_mango::intern::{self, InternError};
use serde::Serialize;
use ts_rs::TS;

/// Whether the team-panel section is offered for the selected account.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "camelCase")]
pub struct TeamPanelStatus {
    /// Show the section: the team panel is waiting to link this account.
    pub show: bool,
    /// `owner` / `engineer` / `support` when the team list says so.
    pub rank: Option<String>,
}

/// What a link code is for.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "camelCase")]
pub struct TeamPanelLinkInfo {
    /// The panel login the account will be linked to.
    pub login: String,
    /// The Minecraft account the code was made for.
    pub name: String,
    /// Its uuid (32 hex digits, no dashes).
    pub uuid: String,
    /// Whether the selected launcher account is that account.
    pub same_account: bool,
}

/// A finished link.
#[derive(Debug, Clone, PartialEq, Eq, Serialize, TS)]
#[serde(rename_all = "camelCase")]
pub struct TeamPanelLinked {
    pub login: String,
    pub name: String,
}

impl From<InternError> for AppError {
    fn from(e: InternError) -> Self {
        AppError::new(e.code(), e.to_string())
    }
}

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

fn offline_account() -> AppError {
    AppError::new(
        "intern.offline_account",
        "Offline accounts cannot be linked to the team panel",
    )
}

fn no_account() -> AppError {
    AppError::new("no_account", "No account selected; add an account first")
}

impl AppService {
    /// Whether to show the team-panel section for the selected account.
    pub async fn intern_status(&self) -> Res<TeamPanelStatus> {
        // The section exists only while the team panel waits for this very
        // account (someone asked for a code on the website); everyone else
        // never sees it.
        let inner = &self.inner;
        let Some(uuid) = inner.with_store(|s| s.selected_account().map(|a| a.uuid.clone())) else {
            return Ok(TeamPanelStatus {
                show: false,
                rank: None,
            });
        };
        let Some(key) = intern::compact_uuid(&uuid) else {
            return Ok(TeamPanelStatus {
                show: false,
                rank: None,
            });
        };
        let show = intern::pending(&inner.opts.intern_base, &key).await;
        Ok(TeamPanelStatus { show, rank: None })
    }

    /// What a link code is for (changes nothing on the panel).
    pub async fn intern_link_info(&self, code: String) -> Res<TeamPanelLinkInfo> {
        let code = intern::normalize_code(&code)?;
        let selected = self
            .inner
            .with_store(|s| s.selected_account().map(|a| a.uuid.clone()))
            .ok_or_else(no_account)?;
        let info = intern::info(&self.inner.opts.intern_base, &code).await?;
        let same_account = intern::compact_uuid(&selected).as_deref() == Some(info.uuid.as_str());
        Ok(TeamPanelLinkInfo {
            login: info.login,
            name: info.name,
            uuid: info.uuid,
            same_account,
        })
    }

    /// Link the selected account to the panel login of `code`: challenge,
    /// Mojang join with the account's token, confirm.
    pub async fn intern_link_confirm(&self, code: String) -> Res<TeamPanelLinked> {
        let code = intern::normalize_code(&code)?;
        let inner = &self.inner;
        let account = inner
            .with_store(|s| s.selected_account().cloned())
            .ok_or_else(no_account)?;
        if account.kind != mango_core::AccountType::Microsoft {
            return Err(offline_account());
        }
        // The same fresh credentials a launch uses (refreshed if needed).
        let creds = self.launch_credentials(&account.uuid).await?;
        if creds.offline {
            return Err(offline_account());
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
        tracing::info!("account linked to the team panel");
        Ok(TeamPanelLinked {
            login: ok.login,
            name: ok.name,
        })
    }
}
