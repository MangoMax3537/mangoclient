<script lang="ts">
  import PlusIcon from 'phosphor-svelte/lib/PlusIcon';
  import CheckIcon from 'phosphor-svelte/lib/CheckIcon';
  import { tip } from '../lib/tooltip';
  import TrashIcon from 'phosphor-svelte/lib/TrashIcon';
  import ArrowsClockwiseIcon from 'phosphor-svelte/lib/ArrowsClockwiseIcon';
  import LockKeyIcon from 'phosphor-svelte/lib/LockKeyIcon';
  import SignInIcon from 'phosphor-svelte/lib/SignInIcon';
  import Tile from './Tile.svelte';
  import ConfirmDialog from './ConfirmDialog.svelte';
  import MicrosoftButton from './MicrosoftButton.svelte';
  import PersistNotice from './PersistNotice.svelte';
  import { accountNeedsLogin, actions, app, auth, errorText, nav, t, toast } from '../lib/stores.svelte';
  import type { PublicAccount } from '../lib/types';

  let name = $state('');
  let error = $state('');
  let busy = $state(false);
  let pendingRemove = $state<PublicAccount | null>(null);
  let root: HTMLDivElement | undefined = $state();

  const valid = (s: string) => /^[A-Za-z0-9_]{3,16}$/.test(s);

  async function add(e: SubmitEvent) {
    e.preventDefault();
    if (!valid(name)) { error = t('accounts.nameInvalid'); return; }
    busy = true; error = '';
    try { await actions.addOffline(name); name = ''; } catch (err) { error = errorText(err); }
    busy = false;
  }
  // the arrows spin while the session is renewed (at least one turn, so a quick renewal is still seen), then a check shows briefly
  let spinning = $state<Record<string, boolean>>({});
  let renewed = $state<Record<string, boolean>>({});
  async function refreshOne(a: PublicAccount) {
    if (spinning[a.uuid]) return;
    spinning[a.uuid] = true;
    const [ok] = await Promise.all([actions.refreshAccount(a.uuid), new Promise((r) => setTimeout(r, 1000))]);
    spinning[a.uuid] = false;
    if (!ok) return;
    renewed[a.uuid] = true;
    setTimeout(() => { renewed[a.uuid] = false; }, 1200);
  }
  async function confirmRemove() {
    const a = pendingRemove;
    pendingRemove = null;
    if (!a) return;
    await actions.removeAccount(a.uuid);
    toast(t('accounts.removed', { name: a.name }), 'info');
  }
  function onDoc(e: MouseEvent) {
    if (root && !root.contains(e.target as Node)) nav.accounts = false;
  }
  function onKey(e: KeyboardEvent) { if (e.key === 'Escape' && !pendingRemove) nav.accounts = false; }
  $effect(() => { root?.querySelector<HTMLElement>('button, input')?.focus(); });
</script>

<svelte:document onclick={onDoc} onkeydown={onKey} />
<div class="pop" bind:this={root} role="dialog" aria-label={t('accounts.title')}>
  <h2 class="ttl">{t('accounts.title')}</h2>
  <PersistNotice />
  <ul>
    {#each app.accounts as a (a.uuid)}
      {@const active = a.uuid === app.config?.selectedAccount}
      {@const relogin = accountNeedsLogin(a)}
      <li class:active>
        <!-- the whole row picks the account; the active one has the mango bar and says "Active" -->
        <button class="pick" type="button" onclick={() => actions.selectAccount(a.uuid)} aria-pressed={active} aria-label="{t('accounts.select')}: {a.name}">
          <Tile kind="account" id={a.uuid} src={a.headUrl} size={32} radius={0} />
          <span class="who"><b>{a.name}</b><span class="kind">({a.type === 'microsoft' ? t('accounts.msa') : t('accounts.offline')})</span></span>
        </button>
        <div class="acts">
          {#if a.type === 'microsoft' && !relogin}
            <button class="btn ghost ic" type="button" class:ok={renewed[a.uuid]} disabled={spinning[a.uuid] || !!auth.refreshing[a.uuid]} aria-label="{t('accounts.refresh')}: {a.name}" use:tip={{ text: t('accounts.refresh'), side: 'top' }} onclick={() => refreshOne(a)}>
              {#if renewed[a.uuid]}<span class="pop-in"><CheckIcon weight="bold" size={14} aria-hidden="true" /></span>
              {:else}<span class:spin={spinning[a.uuid] || !!auth.refreshing[a.uuid]}><ArrowsClockwiseIcon weight="bold" size={14} aria-hidden="true" /></span>{/if}
            </button>
          {/if}
          <button class="btn ghost ic del" type="button" aria-label="{t('accounts.remove')}: {a.name}" use:tip={{ text: t('accounts.remove'), side: 'top' }} onclick={() => (pendingRemove = a)}><TrashIcon weight="bold" size={14} aria-hidden="true" /></button>
        </div>
        {#if a.credentialsLocked || relogin}
          <div class="flags">
            {#if a.credentialsLocked}
              <span class="flag" title={t('accounts.lockedHint')}><LockKeyIcon weight="bold" size={12} aria-hidden="true" />{t('accounts.locked')}<span class="sr-only">. {t('accounts.lockedHint')}</span></span>
            {/if}
            {#if relogin}
              <button class="btn accent small" type="button" disabled={auth.signingIn} title={t('accounts.expiredHint')} aria-label="{t('accounts.signInAgain')}: {a.name}. {t('accounts.expiredHint')}" onclick={() => actions.signInMicrosoft()}>
                <SignInIcon weight="bold" size={12} aria-hidden="true" />{t('accounts.signInAgain')}
              </button>
            {/if}
          </div>
        {/if}
      </li>
    {:else}
      <li class="hint empty">{t('accounts.empty')}</li>
    {/each}
  </ul>
  <div class="add">
    <MicrosoftButton />
    <form onsubmit={add}>
      <div class="row">
        <input id="offname" class="field" bind:value={name} placeholder={t('accounts.offlinePlaceholder')} aria-label={t('accounts.addOffline')} maxlength="16" autocomplete="off" aria-invalid={!!error} aria-describedby={error ? 'offerr' : undefined} />
        <button class="btn ic add-btn" type="submit" disabled={busy || !name.trim()} aria-label={t('accounts.addOffline')} use:tip={{ text: t('accounts.addOffline'), side: 'top' }}><PlusIcon weight="bold" size={16} aria-hidden="true" /></button>
      </div>
      {#if error}<div id="offerr" class="err" role="alert">{error}</div>{/if}
    </form>
  </div>
  {#if pendingRemove}
    <ConfirmDialog title={t('accounts.removeTitle', { name: pendingRemove.name })} body={pendingRemove.type === 'microsoft' ? t('accounts.removeBodyMs') : t('accounts.removeBody')}
      confirmLabel={t('accounts.remove')} danger onconfirm={confirmRemove} oncancel={() => (pendingRemove = null)} />
  {/if}
</div>

<style>
  .pop { position: absolute; left: 60px; bottom: 0; z-index: 30; width: 340px; max-height: calc(100vh - 48px); overflow-y: auto; overflow-x: hidden; display: grid; grid-template-columns: minmax(0, 1fr); gap: 12px; box-sizing: border-box; padding: 14px; text-align: left; }
  .ttl { font: 700 var(--fs-lg) var(--font-display); margin: 0 2px; }
  ul { list-style: none; margin: 0; padding: 0; display: grid; grid-template-columns: minmax(0, 1fr); gap: 2px; }
  li { position: relative; display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: center; }
  li:hover, li:focus-within { background: var(--ink-3); }
  li.active { background: var(--ink-3); box-shadow: inset 2px 0 0 var(--accent-fill); }
  .pick { min-width: 0; display: flex; align-items: center; height: 48px; gap: 10px; padding: 8px 10px; text-align: left; color: var(--paper); }
  .who { flex: 1; display: flex; align-items: center; gap: 6px; min-width: 0; white-space: nowrap; line-height: 1; }
  .who b { overflow: hidden; text-overflow: ellipsis; font-weight: 600; }
  .kind { flex: none; font-size: var(--fs-sm); color: var(--paper-mute); }
  .acts { display: flex; align-items: center; height: 48px; padding-right: 6px; opacity: 0.45; transition: opacity var(--dur) var(--ease); }
  li:hover .acts, li:focus-within .acts { opacity: 1; }
  .ic { width: 30px; height: 30px; padding: 0; display: inline-grid; place-items: center; flex: none; }
  .ic span { display: inline-flex; }
  .del:hover:not(:disabled) { color: var(--tomato); }
  .flags { grid-column: 1 / -1; display: flex; flex-wrap: wrap; align-items: center; gap: 8px; padding: 0 10px 8px 52px; }
  .flag { display: inline-flex; align-items: center; gap: 4px; font-size: var(--fs-xs); color: var(--mango); }
  .empty { padding: 6px 2px; }
  .spin { display: inline-flex; animation: spin 1s linear infinite; }
  .ic.ok, .ic.ok:disabled { color: var(--leaf); opacity: 1; }
  .pop-in { display: inline-flex; animation: pop-in var(--dur) var(--ease); }
  @keyframes pop-in { from { transform: scale(0.4); opacity: 0; } }
  /* the spinner is a status, it keeps turning like the server refresh; only the check's pop is dropped */
  @media (prefers-reduced-motion: reduce) { .pop-in { animation: none; } }
  @keyframes spin { to { transform: rotate(360deg); } }
  .add { display: grid; gap: 8px; padding-top: 12px; border-top: 1px solid var(--line-soft); }
  form { display: grid; gap: 6px; }
  .row { display: flex; gap: 6px; }
  .row .field { flex: 1; width: 0; }
  .add-btn { width: 36px; height: 36px; }
</style>
