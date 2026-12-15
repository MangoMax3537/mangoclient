// Whether the team panel is waiting to link the selected account right now. Settings asks every few seconds while it is open;
// the Team-Panel row and its search entry exist only while this is true.
export const teamPanel = $state({ pending: false });
