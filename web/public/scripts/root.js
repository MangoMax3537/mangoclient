// The root page: German browsers go to /de/, everyone else to /en/ (a meta refresh does the same for /en/ without script).
(() => {
  const to = document.currentScript.dataset.to || '/';
  const langs = (navigator.languages && navigator.languages.length ? navigator.languages : [navigator.language || 'en']).map((l) => l.toLowerCase());
  location.replace(`/${langs[0].startsWith('de') ? 'de' : 'en'}${to}${location.hash}`);
})();
