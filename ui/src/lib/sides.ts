// Where a mod can be used, from Modrinth's client_side / server_side (`required | optional | unsupported | unknown`).
// "Client-sided" means: it works on the player's game WITHOUT the server having it (a server that needs it too, e.g. Vein Miner, makes it not
// client-sided). The same rule the other way for "server-sided".
//   client  - works on the client alone (the server does not need it)
//   server  - only the server needs it (players never install it)
//   either  - optional on both sides: works on either side alone
//   both    - the server must have it and players use it too (e.g. Vein Miner)
export type Side = 'client' | 'server' | 'either' | 'both';

const known = (v: string | null | undefined): v is string => !!v && v !== 'unknown';

export function sideOf(client: string | null | undefined, server: string | null | undefined): Side | null {
  if (!known(client) && !known(server)) return null;
  const c = known(client) ? client : 'unknown', s = known(server) ? server : 'unknown';
  // the server must have it and players use it too (Vein Miner): both sides need it
  if (s === 'required' && c !== 'unsupported') return 'both';
  // players never need it
  if (c === 'unsupported') return s !== 'unsupported' ? 'server' : null;
  // works in the player's game without the server having it
  if (s === 'optional' && c === 'optional') return 'either';
  return 'client';
}
/** Which icons a side shows: the client screen, the server rack, or both. */
export const sideIcons = (s: Side): { client: boolean; server: boolean } => ({ client: s !== 'server', server: s !== 'client' });
