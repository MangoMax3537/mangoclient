<script lang="ts">
  // "Team panel": link the selected Minecraft account to a login of intern.mangoclient.com. The panel shows a code bound to one panel
  // login and one Minecraft account. "Prüfen" only reads what the code is for (intern_link_info); the link itself (challenge, Mojang
  // join, confirm: intern_link_confirm) starts only on the explicit "Verknüpfen" click and only for the account the code was made for.
  // Shown only while the team panel waits to link this account (someone asked for a code on the website); never to anyone else.
  // Checked when Settings opens and every few seconds while it stays open.
  import CircleNotchIcon from 'phosphor-svelte/lib/CircleNotchIcon';
  import LinkIcon from 'phosphor-svelte/lib/LinkIcon';
  import MagnifyingGlassIcon from 'phosphor-svelte/lib/MagnifyingGlassIcon';
  import XIcon from 'phosphor-svelte/lib/XIcon';
  import SettingRow from './SettingRow.svelte';
  import Tile from './Tile.svelte';
  import type { TeamPanelLinkInfo } from '../lib/generated';
  import { app, errorText, getApi, selectedAccount, t } from '../lib/stores.svelte';
  import { compactUuid, isValidCode, linkVerdict, normalizeCode } from '../lib/teamLink';

  const acc = $derived(selectedAccount());
  const accId = $derived(acc?.uuid ?? null);
  let show = $state(false);
  let code = $state('');
  let busy = $state<'' | 'check' | 'link'>('');
  let info = $state<TeamPanelLinkInfo | null>(null);
  let result = $state<{ ok: boolean; text: string } | null>(null);

  $effect(() => {
    const id = accId;
    let alive = true;
    result = null;
    info = null;
    if (!id) { show = false; return; }
    // stays open while a check, a link or its result is on screen, even when the request is no longer pending
    const ask = () => getApi().internStatus().then((s) => { if (alive) show = s.show || !!info || busy !== '' || !!result; }).catch(() => {});
    ask();
    const timer = setInterval(() => { if (!document.hidden) ask(); }, 4000);
    return () => { alive = false; clearInterval(timer); };
  });

  const valid = $derived(isValidCode(code));
  const offline = $derived(acc?.type !== 'microsoft');
  const verdict = $derived(info ? linkVerdict(info, acc) : null);
  /** The head of the code's account when it is one of the launcher's accounts (else the fallback icon). */
  const infoAccount = $derived(info ? app.accounts.find((a) => compactUuid(a.uuid) === info?.uuid) ?? null : null);

  async function check() {
    if (!valid || busy || offline) return;
    busy = 'check'; result = null; info = null;
    try {
      info = await getApi().internLinkInfo({ code: normalizeCode(code) });
    } catch (e) {
      result = { ok: false, text: errorText(e) };
    }
    busy = '';
  }

  async function link() {
    if (!info || verdict !== 'ok' || busy) return;
    busy = 'link'; result = null;
    try {
      const r = await getApi().internLinkConfirm({ code: normalizeCode(code) });
      result = { ok: true, text: t('intern.done', { login: r.login }) };
      info = null;
      code = '';
    } catch (e) {
      result = { ok: false, text: errorText(e) };
    }
    busy = '';
  }

  function cancel() {
    info = null;
    result = null;
  }
</script>

{#if show && acc}
  <SettingRow id="teamPanel" stack label={t('intern.title')} hint={t('intern.hint')} forId="intern-code">
    <div class="tp">
      {#if offline}
        <p class="note">{t('intern.offlineAccount', { name: acc.name })}</p>
      {:else}
        <form class="row" onsubmit={(e) => { e.preventDefault(); void check(); }}>
          <input id="intern-code" class="field mono code" placeholder="K7QF-M2XA" maxlength="12" autocomplete="off" autocapitalize="characters" spellcheck="false"
            aria-label={t('intern.code')} value={code} disabled={busy !== '' || info !== null}
            oninput={(e) => { code = e.currentTarget.value.toUpperCase(); e.currentTarget.value = code; result = null; }} />
          {#if !info}
            <button class="btn" type="submit" disabled={!valid || busy !== ''} aria-busy={busy === 'check'}>
              {#if busy === 'check'}<span class="spin"><CircleNotchIcon weight="bold" size={16} aria-hidden="true" /></span>{t('intern.checking')}
              {:else}<MagnifyingGlassIcon weight="bold" size={16} aria-hidden="true" />{t('intern.check')}{/if}
            </button>
          {/if}
        </form>
      {/if}

      {#if info}
        <div class="card">
          <p class="who">
            <Tile kind="account" id={infoAccount?.uuid ?? info.uuid} src={infoAccount?.headUrl} size={28} radius={0} alt={info.name} />
            <span>{t('intern.info', { login: info.login, name: info.name })}</span>
          </p>
          {#if verdict === 'wrongAccount'}
            <p class="res bad" role="alert">{t('intern.wrongAccount', { name: info.name })}</p>
            <div class="row"><button class="btn" type="button" onclick={cancel}><XIcon weight="bold" size={16} aria-hidden="true" />{t('intern.cancel')}</button></div>
          {:else}
            <div class="row">
              <button class="btn accent" type="button" onclick={() => void link()} disabled={busy !== ''} aria-busy={busy === 'link'}>
                {#if busy === 'link'}<span class="spin"><CircleNotchIcon weight="bold" size={16} aria-hidden="true" /></span>{t('intern.linking')}
                {:else}<LinkIcon weight="bold" size={16} aria-hidden="true" />{t('intern.link')}{/if}
              </button>
              <button class="btn" type="button" onclick={cancel} disabled={busy !== ''}><XIcon weight="bold" size={16} aria-hidden="true" />{t('intern.cancel')}</button>
            </div>
          {/if}
        </div>
      {/if}

      <p class="res" class:ok={result?.ok} class:bad={result && !result.ok} role="status" aria-live="polite">{result?.text ?? ''}</p>
    </div>
  </SettingRow>
{/if}

<style>
  .tp { display: grid; gap: 8px; }
  .note { margin: 0; color: var(--paper-mute); font-size: var(--fs-sm); }
  .card { display: grid; gap: 8px; }
  .who { margin: 0; display: flex; align-items: center; gap: 10px; font-size: var(--fs-sm); }
  .row { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
  .code { width: 150px; letter-spacing: 0.08em; text-transform: uppercase; }
  .res { margin: 0; min-height: 1.2em; font-size: var(--fs-sm); }
  .res.ok { color: var(--leaf); }
  .res.bad { color: var(--tomato); }
</style>
