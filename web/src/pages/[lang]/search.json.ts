// /en/search.json and /de/search.json: the docs search index, loaded by site.js on the first focus of the search field.
import type { APIRoute } from 'astro';
import { LANGS, type Lang } from '../../lib/site';
import { searchIndex } from '../../lib/docs';
export const getStaticPaths = () => LANGS.map((lang) => ({ params: { lang } }));
export const GET: APIRoute = ({ params }) => new Response(JSON.stringify(searchIndex(params.lang as Lang)), { headers: { 'content-type': 'application/json' } });
