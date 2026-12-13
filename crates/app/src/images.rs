//! `AppService::image`: the async half of the image protocol (remote icons).

use crate::error::{AppError, Res};
use crate::image_protocol::{resolve, sniff_extension, Image, ImageError, RemoteImage};
use crate::service::AppService;

/// Remote images (icons, gallery shots) larger than this are refused.
const MAX_REMOTE_IMAGE: usize = 8 * 1024 * 1024;

impl AppService {
    /// Resolve a `mangoimg://` URL, fetching a remote Modrinth image into the
    /// cache first when needed. The protocol handler calls this.
    pub async fn image(&self, url: &str) -> Result<Image, ImageError> {
        let paths = &self.inner.paths;
        if let Some(arg) = url.strip_prefix("mangoimg://pick/") {
            return self.picked_preview(arg).await;
        }
        match resolve(paths, url) {
            Err(ImageError::NeedsFetch(remote)) => {
                if let Err(e) = self.fetch_remote_image(&remote).await {
                    tracing::debug!("remote image {} not cached: {e}", remote.url);
                    return Err(ImageError::NotFound);
                }
                resolve(paths, url)
            }
            other => other,
        }
    }

    /// `mangoimg://pick/<base64url path>`: the preview of an image the user just picked in the native dialog or dropped on the window,
    /// before it is applied. Only a path that is still granted for an image (see `path_grants`) is read, at most 10 MB, and only when its
    /// bytes really are an image; the grant is not used up.
    async fn picked_preview(&self, arg: &str) -> Result<Image, ImageError> {
        use base64::Engine as _;
        const MAX_PREVIEW: u64 = 10 * 1024 * 1024;
        let raw = base64::engine::general_purpose::URL_SAFE_NO_PAD
            .decode(arg.trim_end_matches('='))
            .map_err(|_| ImageError::BadUrl)?;
        let path = String::from_utf8(raw).map_err(|_| ImageError::BadUrl)?;
        if crate::path_grants::reject_special_path(&path).is_err() {
            return Err(ImageError::Forbidden);
        }
        self.inner
            .grants
            .peek(crate::path_grants::GrantKind::Image, &path)
            .map_err(|_| ImageError::Forbidden)?;
        let file = std::path::PathBuf::from(&path);
        let data = tokio::task::spawn_blocking(move || -> Option<Vec<u8>> {
            let meta = std::fs::metadata(&file).ok()?;
            if !meta.is_file() || meta.len() > MAX_PREVIEW {
                return None;
            }
            std::fs::read(&file).ok()
        })
        .await
        .ok()
        .flatten()
        .ok_or(ImageError::NotFound)?;
        let mime = match sniff_extension(&data) {
            Some("png") => "image/png",
            Some("jpg") => "image/jpeg",
            Some("webp") => "image/webp",
            Some("gif") => "image/gif",
            _ => return Err(ImageError::Forbidden),
        };
        Ok(Image::Bytes { data, mime })
    }

    /// Only https (http in tests) and the allow-listed CDN hosts.
    pub(crate) fn check_icon_host(&self, raw: &str) -> Res<()> {
        let opts = &self.inner.opts;
        let url = url::Url::parse(raw).map_err(|_| AppError::validation("bad url"))?;
        let scheme_ok = url.scheme() == "https" || (opts.icon_allow_http && url.scheme() == "http");
        let host_ok = url
            .host_str()
            .is_some_and(|h| opts.icon_hosts.iter().any(|a| a.eq_ignore_ascii_case(h)));
        if !scheme_ok || !host_ok {
            return Err(AppError::new("forbidden_host", "Image host is not allowed"));
        }
        Ok(())
    }

    async fn fetch_remote_image(&self, remote: &RemoteImage) -> Res<()> {
        let opts = &self.inner.opts;
        self.check_icon_host(&remote.url)?;
        let bytes = mango_net::get_bytes(&remote.url, &opts.fetch).await?;
        if bytes.len() > MAX_REMOTE_IMAGE {
            return Err(AppError::new("image_too_large", "Image is too large"));
        }
        let ext =
            sniff_extension(&bytes).ok_or_else(|| AppError::new("not_an_image", "Not an image"))?;
        let dest = remote.stem.with_extension(ext);
        tokio::task::spawn_blocking(move || -> std::io::Result<()> {
            if let Some(dir) = dest.parent() {
                std::fs::create_dir_all(dir)?;
            }
            let mut tmp = dest.clone().into_os_string();
            tmp.push(".part");
            std::fs::write(&tmp, &bytes)?;
            std::fs::rename(&tmp, &dest)
        })
        .await??;
        Ok(())
    }
}
