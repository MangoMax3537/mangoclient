import '../app.css';
import { mount } from 'svelte';
import Menu from './Menu.svelte';
import { send } from './bridge.svelte';
import { installSpinner } from '../lib/spinner';

// loading circles turn (the launcher's .spin is driven from JS, see lib/spinner.ts)
installSpinner();

mount(Menu, { target: document.getElementById('app')! });
send({ t: 'ready' });
// the game asks again when it missed that (the page loaded in the background while no menu was open to hear it)
(window as unknown as { mangoHello: () => void }).mangoHello = () => send({ t: 'ready' });
