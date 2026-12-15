<script lang="ts">
  // "Sign in to the team panel": the browser login of intern.mangoclient.com shows a code; typing it here lets the launcher prove its
  // Minecraft account to the panel (Rust: intern_confirm_code). Shown only for team accounts (intern_status; also when the team list
  // cannot be read, then the panel decides).
  import CircleNotchIcon from 'phosphor-svelte/lib/CircleNotchIcon';
  import ShieldCheckIcon from 'phosphor-svelte/lib/ShieldCheckIcon';
  import SettingRow from './SettingRow.svelte';
  import Tile from './Tile.svelte';
  import { errorText, getApi, selectedAccount, t } from '../lib/stores.svelte';

  const acc = $derived(selectedAccount());
  const accId = $derived(acc?.uuid ?? null);
  let show = $state(false);
  let code = $state('');
  let busy = $state(false);
  let result = $state<{ ok: boolean; text: string } | null>(null);

  $effect(() => {
    const id = accId;
    let alive = true;
    result = null;
    if (!id) { show = false; return; }
    getApi().internStatus().then((s) => { if (alive) show = s.show; }).catch(() => { if (alive) show = true; });
    return () => { alive = false; };
  });

  /** Same rule as the Rust side: uppercase, without spaces and dashes, 8 of A-Z and 2-9. */
  const norm = $derived(code.toUpperCase().replace(/[\s-]/g, ''));
  const valid = $derived(/^[A-Z2-9]{8}$/.test(norm));
  const offline = $derived(acc?.type !== 'microsoft');

  async function confirm() {
    if (!valid || busy || offline) return;
    busy = true; result = null;
    try {
      const r = await getApi().internConfirmCode({ code: norm });
      result = { ok: true, text: t('intern.done', { name: r.name }) };
      code = '';
    } catch (e) {
      result = { ok: false, text: errorText(e) };
    }
    busy = false;
  }
</script>

{#if show && acc}
  <SettingRow id="teamPanel" stack label={t('intern.title')} hint={t('intern.hint')} forId="intern-code">
    <div class="tp">
      <p class="who">
        <Tile kind="account" id={acc.uuid} src={acc.headUrl} size={20} radius={0} />
        <span>{offline ? t('intern.offlineAccount', { name: acc.name }) : t('intern.account', { name: acc.name })}</span>
      </p>
      <form class="row" onsubmit={(e) => { e.preventDefault(); void confirm(); }}>
        <input id="intern-code" class="field mono code" placeholder="K7QF-M2XA" maxlength="12" autocomplete="off" autocapitalize="characters" spellcheck="false"
          aria-label={t('intern.code')} value={code} disabled={busy || offline}
          oninput={(e) => { code = e.currentTarget.value.toUpperCase(); e.currentTarget.value = code; result = null; }} />
        <button class="btn accent" type="submit" disabled={!valid || busy || offline} aria-busy={busy}>
          {#if busy}<span class="spin"><CircleNotchIcon weight="bold" size={16} aria-hidden="true" /></span>{t('intern.confirming')}
          {:else}<ShieldCheckIcon weight="bold" size={16} aria-hidden="true" />{t('intern.confirm')}{/if}
        </button>
      </form>
      <p class="res" class:ok={result?.ok} class:bad={result && !result.ok} role="status" aria-live="polite">{result?.text ?? ''}</p>
    </div>
  </SettingRow>
{/if}

<style>
  .tp { display: grid; gap: 8px; }
  .who { margin: 0; display: flex; align-items: center; gap: 8px; color: var(--paper-mute); font-size: var(--fs-sm); }
  .row { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
  .code { width: 150px; letter-spacing: 0.08em; text-transform: uppercase; }
  .res { margin: 0; min-height: 1.2em; font-size: var(--fs-sm); }
  .res.ok { color: var(--leaf); }
  .res.bad { color: var(--tomato); }
</style>
