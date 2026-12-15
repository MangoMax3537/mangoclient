'use strict';
/*
 * Passkeys for the team panel. The server (go-webauthn) sends the options as
 * JSON with base64url strings where the browser wants ArrayBuffers; this file
 * converts them, runs the ceremony and turns the credential back into JSON.
 */
(function () {
  function fromB64url(value) {
    if (value instanceof ArrayBuffer) return value;
    const b64 = String(value).replace(/-/g, '+').replace(/_/g, '/');
    const padded = b64 + '='.repeat((4 - (b64.length % 4)) % 4);
    const bin = atob(padded);
    const out = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
    return out.buffer;
  }

  function toB64url(buffer) {
    if (!buffer) return undefined;
    const bytes = new Uint8Array(buffer);
    let bin = '';
    for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
    return btoa(bin).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  }

  // The server wraps the options as {publicKey: {...}}; accept a bare object too.
  function publicKeyOf(options) {
    const src = options && options.publicKey ? options.publicKey : options;
    const pk = Object.assign({}, src);
    pk.challenge = fromB64url(pk.challenge);
    if (pk.user) pk.user = Object.assign({}, pk.user, { id: fromB64url(pk.user.id) });
    const ids = (list) => (list || []).map((c) => Object.assign({}, c, { id: fromB64url(c.id) }));
    if (pk.excludeCredentials) pk.excludeCredentials = ids(pk.excludeCredentials);
    if (pk.allowCredentials) pk.allowCredentials = ids(pk.allowCredentials);
    return pk;
  }

  function serialise(cred) {
    const r = cred.response;
    const response = { clientDataJSON: toB64url(r.clientDataJSON) };
    if (r.attestationObject) response.attestationObject = toB64url(r.attestationObject);
    if (r.authenticatorData) response.authenticatorData = toB64url(r.authenticatorData);
    if (r.signature) response.signature = toB64url(r.signature);
    if (r.userHandle) response.userHandle = toB64url(r.userHandle);
    if (typeof r.getTransports === 'function') {
      try { response.transports = r.getTransports(); } catch { /* optional */ }
    }
    let ext = {};
    try { ext = cred.getClientExtensionResults ? cred.getClientExtensionResults() : {}; } catch { /* optional */ }
    return {
      id: cred.id,
      rawId: toB64url(cred.rawId),
      type: cred.type,
      response,
      authenticatorAttachment: cred.authenticatorAttachment || undefined,
      clientExtensionResults: ext,
    };
  }

  window.MangoPasskey = {
    supported() {
      return typeof window.PublicKeyCredential === 'function' && !!navigator.credentials;
    },
    async create(options) {
      const cred = await navigator.credentials.create({ publicKey: publicKeyOf(options) });
      return serialise(cred);
    },
    async get(options) {
      const cred = await navigator.credentials.get({ publicKey: publicKeyOf(options) });
      return serialise(cred);
    },
    // Plain German for what browsers throw.
    message(error) {
      switch (error && error.name) {
        case 'NotAllowedError': return 'Abgebrochen oder Zeit abgelaufen.';
        case 'AbortError': return 'Abgebrochen.';
        case 'InvalidStateError': return 'Dieser Passkey ist auf diesem Gerät schon angelegt.';
        case 'SecurityError': return 'Der Browser erlaubt Passkeys für diese Adresse nicht.';
        case 'NotSupportedError': return 'Dieses Gerät kann so einen Passkey nicht anlegen.';
        default: return 'Passkey fehlgeschlagen' + (error && error.message ? ': ' + error.message : '.');
      }
    },
  };
}());
