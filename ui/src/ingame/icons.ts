// The menu's glyphs: the launcher's Phosphor icons, bold, as components. The module keys match mod/tools/generate-icons.js.
import type { Component } from 'svelte';
import SquaresFour from 'phosphor-svelte/lib/SquaresFourIcon';
import Layout from 'phosphor-svelte/lib/LayoutIcon';
import Eye from 'phosphor-svelte/lib/EyeIcon';
import Sword from 'phosphor-svelte/lib/SwordIcon';
import MusicNotes from 'phosphor-svelte/lib/MusicNotesIcon';
import Stack from 'phosphor-svelte/lib/StackIcon';
import TShirt from 'phosphor-svelte/lib/TShirtIcon';
import Monitor from 'phosphor-svelte/lib/MonitorIcon';
import GameController from 'phosphor-svelte/lib/GameControllerIcon';
import SlidersHorizontal from 'phosphor-svelte/lib/SlidersHorizontalIcon';
import CameraRotate from 'phosphor-svelte/lib/CameraRotateIcon';
import Gear from 'phosphor-svelte/lib/GearIcon';
import Gauge from 'phosphor-svelte/lib/GaugeIcon';
import WifiHigh from 'phosphor-svelte/lib/WifiHighIcon';
import Cpu from 'phosphor-svelte/lib/CpuIcon';
import MapPin from 'phosphor-svelte/lib/MapPinIcon';
import Compass from 'phosphor-svelte/lib/CompassIcon';
import Tree from 'phosphor-svelte/lib/TreeIcon';
import Sun from 'phosphor-svelte/lib/SunIcon';
import HardDrives from 'phosphor-svelte/lib/HardDrivesIcon';
import Wind from 'phosphor-svelte/lib/WindIcon';
import Shield from 'phosphor-svelte/lib/ShieldIcon';
import ChartBar from 'phosphor-svelte/lib/ChartBarIcon';
import BowlFood from 'phosphor-svelte/lib/BowlFoodIcon';
import Flask from 'phosphor-svelte/lib/FlaskIcon';
import Package from 'phosphor-svelte/lib/PackageIcon';
import CursorClick from 'phosphor-svelte/lib/CursorClickIcon';
import ArrowsOut from 'phosphor-svelte/lib/ArrowsOutIcon';
import Flame from 'phosphor-svelte/lib/FlameIcon';
import Keyboard from 'phosphor-svelte/lib/KeyboardIcon';
import ArrowsOutCardinal from 'phosphor-svelte/lib/ArrowsOutCardinalIcon';
import Timer from 'phosphor-svelte/lib/TimerIcon';
import Clock from 'phosphor-svelte/lib/ClockIcon';
import MagnifyingGlassPlus from 'phosphor-svelte/lib/MagnifyingGlassPlusIcon';
import Crosshair from 'phosphor-svelte/lib/CrosshairIcon';
import VideoCameraSlash from 'phosphor-svelte/lib/VideoCameraSlashIcon';
import Lightbulb from 'phosphor-svelte/lib/LightbulbIcon';
import SealCheck from 'phosphor-svelte/lib/SealCheckIcon';
import ShieldChevron from 'phosphor-svelte/lib/ShieldChevronIcon';
import Bomb from 'phosphor-svelte/lib/BombIcon';
import Ghost from 'phosphor-svelte/lib/GhostIcon';
import Cube from 'phosphor-svelte/lib/CubeIcon';
import SunDim from 'phosphor-svelte/lib/SunDimIcon';
import Palette from 'phosphor-svelte/lib/PaletteIcon';
import ChatText from 'phosphor-svelte/lib/ChatTextIcon';
import Terminal from 'phosphor-svelte/lib/TerminalIcon';
import CloudFog from 'phosphor-svelte/lib/CloudFogIcon';
import BoundingBox from 'phosphor-svelte/lib/BoundingBoxIcon';
import Rows from 'phosphor-svelte/lib/RowsIcon';
import ArrowsIn from 'phosphor-svelte/lib/ArrowsInIcon';
import Hand from 'phosphor-svelte/lib/HandIcon';
import Sparkle from 'phosphor-svelte/lib/SparkleIcon';
import CloudSun from 'phosphor-svelte/lib/CloudSunIcon';
import MusicNotesSimple from 'phosphor-svelte/lib/MusicNotesSimpleIcon';
import TextAa from 'phosphor-svelte/lib/TextAaIcon';
import Radio from 'phosphor-svelte/lib/RadioIcon';
import Campfire from 'phosphor-svelte/lib/CampfireIcon';
import Skull from 'phosphor-svelte/lib/SkullIcon';
import Door from 'phosphor-svelte/lib/DoorIcon';
import Spiral from 'phosphor-svelte/lib/SpiralIcon';
import Tag from 'phosphor-svelte/lib/TagIcon';
import EyeSlash from 'phosphor-svelte/lib/EyeSlashIcon';
import Snowflake from 'phosphor-svelte/lib/SnowflakeIcon';
import CircleDashed from 'phosphor-svelte/lib/CircleDashedIcon';
import DropSlash from 'phosphor-svelte/lib/DropSlashIcon';
import PuzzlePiece from 'phosphor-svelte/lib/PuzzlePieceIcon';

type Icon = Component<any>; // eslint-disable-line @typescript-eslint/no-explicit-any

/** Pages, by category id. */
export const PAGE_ICONS: Record<string, Icon> = {
  mods: SquaresFour, cosmetics: TShirt, hud: Layout, visuals: Eye, pvp: Sword, overlays: Stack, lyrics: MusicNotes, video: Monitor,
  controls: GameController, client: Gear, minecraft: SlidersHorizontal,
};

/** Modules and mods, by icon key. Glyphs with a slash in the Java menu use the plain glyph here (the slash is drawn by the card). */
export const ICONS: Record<string, Icon> = {
  fps: Gauge, ping: WifiHigh, memory: Cpu, coords: MapPin, direction: Compass, biome: Tree, worldtime: Sun, server: HardDrives,
  speed: Wind, armour: Shield, stats: ChartBar, saturation: BowlFood, potions: Flask, items: Package, cps: CursorClick, reach: ArrowsOut,
  combo: Flame, keystrokes: Keyboard, movement: ArrowsOutCardinal, session: Timer, clock: Clock, zoom: MagnifyingGlassPlus, freelook: CameraRotate,
  crosshair: Crosshair, no_hurt_cam: VideoCameraSlash, fullbright: Lightbulb, mango_badge: SealCheck, lower_shield: ShieldChevron,
  no_explosions: Bomb, no_totem_pop: Ghost, block_overlay: Cube, brightness: SunDim, colour_saturation: Palette, custom_chat: ChatText,
  custom_f3: Terminal, custom_fog: CloudFog, hitboxes: BoundingBox, tab_scoreboard: Rows, ui_scale: ArrowsIn, item_view: Hand,
  particles: Sparkle, weather_time: CloudSun, sky_lyrics: MusicNotesSimple, lyric_style: TextAa, now_playing: MusicNotes,
  music_source: Radio, custom_sky: CloudSun, low_fire: Campfire, hide_scoreboard: Rows, hide_boss_bar: Skull, hide_effects: Flask,
  hide_portal: Door, hide_nausea: Spiral, hide_item_name: Tag, hide_pumpkin: EyeSlash, hide_frost: Snowflake,
  hide_vignette: CircleDashed, hide_underwater: DropSlash,
};

export const FALLBACK: Icon = PuzzlePiece;
export const SLASHED = new Set(['no_explosions', 'no_totem_pop', 'hide_scoreboard', 'hide_boss_bar', 'hide_effects', 'hide_portal', 'hide_nausea', 'hide_item_name', 'hide_frost', 'hide_vignette']);
