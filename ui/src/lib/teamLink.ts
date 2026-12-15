// Team panel account link: pure rules shared by TeamPanelLink.svelte and the mock (same as crates/mango/src/intern.rs).

/** Code alphabet: A-Z without O and I, digits 2-9. */
const CODE = /^[A-HJ-NP-Z2-9]{8}$/;

/** Uppercase, without spaces and dashes. */
export function normalizeCode(raw: string): string {
  return raw.toUpperCase().replace(/[\s-]/g, '');
}

export function isValidCode(raw: string): boolean {
  return CODE.test(normalizeCode(raw));
}

/** 32 lowercase hex digits, dashes removed. */
export function compactUuid(uuid: string): string {
  return uuid.replace(/-/g, '').toLowerCase();
}

export type LinkVerdict = 'ok' | 'offline' | 'wrongAccount';

/**
 * Whether the selected launcher account may link the code. The code is bound to one Minecraft account: any other account is refused
 * before anything is sent (the panel would refuse it too).
 */
export function linkVerdict(
  info: { uuid: string },
  account: { uuid: string; type: string } | null | undefined,
): LinkVerdict {
  if (!account || account.type !== 'microsoft') return 'offline';
  return compactUuid(account.uuid) === compactUuid(info.uuid) ? 'ok' : 'wrongAccount';
}
