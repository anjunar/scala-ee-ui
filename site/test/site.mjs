// The site's Playwright suite (UI8, D3): what the specs share. Routes come from AppRoutes.scala, as the sitemap's do.
import { readFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

import { staticAppRoutes } from '../tools/app-routes.mjs';
import { siteConfig } from '../tools/site-config.mjs';

const here = dirname(fileURLToPath(import.meta.url));

export const basePath = siteConfig.basePath;

/** Every static route of AppRoutes.scala and the one parametrised route 1.1.7's demo prerendered. */
export const routes = [...staticAppRoutes(), '/router/user/42'];

/** The default locale (no prefix) and both prefixed ones. */
export const locales = ['', '/en', '/de'];

export const url = (locale, route) => `${basePath}${locale}${route === '/' && locale ? '' : route}`;

/**
 * What a route may change in the DOM while it hydrates, beyond the empty texts the server writes as `<!--ui:text-->`
 * and the browser turns into text nodes. `within` is the selector every other added or removed node must lie in.
 *
 * - A route that waits for its data is answered later in the browser, and the router renders its page anew then:
 *   1.1.7's router does the same for these three pages (the count of mutations is 1.1.7's, UI8 report).
 * - A virtualized control renders the rows of the real viewport, which the server does not know, and drops the pager
 *   it renders for crawlers: the landing page's table keeps the server's rows and adds those the window shows; the
 *   virtual list trims to them, as in 1.1.7.
 */
export const settling = {
  '/': { within: '.ui-table-view', why: 'the table drops the pager it renders for crawlers and adds the rows the window shows' },
  '/table': { within: '.scalajs-ui-viewport__content', why: 'the route waits for its data (1.1.7)' },
  '/data-grid': { within: '.scalajs-ui-viewport__content', why: 'the route waits for its data (1.1.7)' },
  '/rendering': { within: '.scalajs-ui-viewport__content', why: 'the route waits for its data (1.1.7)' },
  '/virtual-list': { within: '.ui-virtual-list', why: 'the list drops the pager it renders for crawlers and trims to the window (1.1.7)' },
  '/editor': { within: '.scalajs-ui-editor', why: 'the editor adds its rich surface and ribbon to the server\'s textarea (1.1.7)' },
};

/**
 * Records every node the document gains or loses from the end of parsing until the boot's promise resolves, and keeps
 * those that are neither an empty text's swap nor inside `within`: the parser's own insertions are the server's
 * markup, not the hydration's, and styles and scripts Vite adds to the head are left out. Whether a node is inside
 * `within` is decided when it is recorded, since a row a virtualized control adds and drops again is detached later.
 * Runs in the page, as an init script.
 */
export function recordMutations(within) {
  window.__mutations = [];
  const describe = n => n.nodeType === 8 ? `<!--${n.data}-->` : n.nodeType === 3 ? '#text' : n.nodeName;
  const allowedRoots = new WeakSet();
  const inside = target => {
    if (within === null) return false;
    if (target.isConnected) return (target.nodeType === 1 ? target : target.parentElement)?.closest(within) != null;
    let root = target;
    while (root.parentNode) root = root.parentNode;
    return allowedRoots.has(root);
  };
  const handle = records => {
    for (const record of records) {
      const allowed = inside(record.target);
      for (const [sign, list] of [['+', record.addedNodes], ['-', record.removedNodes]])
        for (const node of list) {
          if (allowed) { if (sign === '+') allowedRoots.add(node); continue; }
          if (sign === '+' && record.target === document.head && /^(STYLE|SCRIPT|LINK)$/.test(node.nodeName)) continue;
          if (sign === '-' && node.nodeType === 8 && node.data === 'ui:text') continue;
          if (sign === '+' && node.nodeType === 3 && node.data === '') continue;
          const target = record.target;
          window.__mutations.push(`${sign} ${describe(node)} in ${target.nodeName}.${typeof target.className === 'string' ? target.className : ''}`);
        }
    }
  };
  const observer = new MutationObserver(handle);
  document.addEventListener('readystatechange', () => {
    if (document.readyState === 'interactive') observer.observe(document, { childList: true, subtree: true });
  });
  window.__stopRecording = () => {
    handle(observer.takeRecords());
    observer.disconnect();
  };
}

/** Waits for the boot and returns what `recordMutations` kept. Runs in the page. */
export async function unexpectedMutations() {
  await window.siteBoot;
  window.__stopRecording();
  return window.__mutations;
}

/** A console message that is no fault of the page: Vite's own client in development. */
export const harmless = message => message.type() === 'debug' || message.text().startsWith('[vite]');

// ------------------------------------------------------------------------------------------------------ B-UI3

const markup117 = resolve(here, '..', '..', 'u0', 'results', 'markup-117', 'ssr');

/** 1.1.7's prerendered file of a site route, or null for a page 1.1.7 did not have (the landing page, the charts). */
export function file117(locale, route) {
  if (route === '/' || route === '/charts') return null;
  const page = route === '/overview' ? '' : route.slice(1).replaceAll('/', '__');
  const prefix = locale.slice(1);
  if (!prefix) return page ? `${page}.html` : 'index.html';
  return page ? `${prefix}__${page}.html` : `${prefix}.html`;
}

export const read117 = name => readFile(resolve(markup117, name), 'utf8');

/**
 * The routed page's markup as tokens: tags, comment anchors and texts of `<main>`. Three things are not compared:
 * the product's names (UI8 renamed the product), the text of a code sample (the samples show the new API), and the
 * number of an anonymous class in an anchor's label (`anon$1`), which is the compiler's.
 */
export function pageTokens(html, { anchors = true } = {}) {
  const start = html.indexOf('<main');
  const end = html.indexOf('</main>', start);
  const main = html.slice(start, end + '</main>'.length)
    .replaceAll('Scala JS UI 1.0', 'PRODUCT').replaceAll('Scala EE UI', 'PRODUCT')
    .replaceAll('scalajs-ui', 'PRODUCT').replaceAll('scala-ee-ui', 'PRODUCT')
    .replace(/<!--ui:anon\$\d+:/g, '<!--ui:anon$N:');
  const tokens = main.match(/<!--.*?-->|<[^>]+>|[^<]+/gs) ?? [];
  const named = tokens.map((token, i) =>
    (i > 0 && tokens[i - 1].includes('class="code-block__content"') && !token.startsWith('<')) ? 'CODE' : token);
  return anchors ? named : named.filter(token => !token.startsWith('<!--'));
}

/**
 * Where a page differs from 1.1.7's on purpose. `anchors: false` compares a page without its comment anchors; `tokens`
 * names the tokens of 1.1.7's page, by their start, that may differ; `lineEndings: true` reads 1.1.7's page with LF;
 * `dated` names the class of a control that renders the day it runs, compared only on the day 1.1.7's page was
 * rendered (the function `dated`).
 */
export const intended = {
  '/overview': { tokens: ['The declarative Scala DSL', 'Die deklarative Scala-DSL'], why: 'its introduction names one kernel and JavaFX, not one runtime and TypeScript' },
  '/table': { tokens: ['Dragging the \\"Book\\"', 'The snap-to-grid policy replaces'], why: '1.1.7 showed a stray backslash before the quotes' },
  '/calendar': { tokens: ['<button class="ui-calendar__nav'], dated: 'ui-calendar', why: 'the German page translates the buttons\' labels, as the page asks; 1.1.7 kept them English before and after hydration. Its calendars show the month of the day they render, mark that day as today and disable the days before it, so they are compared only on the day 1.1.7\'s pages were rendered (2026-12-07)' },
  '/carousel': { anchors: false, why: '1.x\'s unkeyed foreach over the slides is a dynamic in 2.0 (6.7, F29), so the anchors around the slides differ; elements and texts do not' },
  '/editor': { lineEndings: true, tokens: ['Markdown: 389 characters'], why: 'the demo\'s Markdown is a multi-line literal, which takes its source file\'s line endings: 1.1.7\'s markup was rendered from U0\'s Windows checkout of 1.1.7, whose sources had CRLF (core.autocrlf), so its text had 13 carriage returns and counted 389 characters; the site\'s sources are LF (376). 1.1.7\'s text is compared with LF' },
};

/** The day a page's calendar marks as today (`data-date` of the cell with `aria-current="date"`), or undefined. */
export const markedToday = html =>
  html.match(/<[^>]*\baria-current="date"[^>]*>/)?.[0].match(/\bdata-date="([^"]+)"/)?.[1];

/**
 * A dated control (`intended`'s `dated`): every element whose class list holds `root` replaced by one token with its
 * children, when the two pages were rendered on different days. On the same day it is compared like the rest.
 */
export function dated(tokens, root) {
  const out = [];
  for (let i = 0; i < tokens.length; i++) {
    const open = tokens[i].match(/^<([a-zA-Z][\w-]*)\b[^>]*\bclass="([^"]*)"/);
    if (!open || !open[2].split(/\s+/).includes(root)) { out.push(tokens[i]); continue; }
    const start = new RegExp(`^<${open[1]}\\b`);
    const end = `</${open[1]}>`;
    for (let depth = 0; i < tokens.length; i++) {
      if (start.test(tokens[i]) && !tokens[i].endsWith('/>')) depth++;
      else if (tokens[i] === end) depth--;
      if (depth === 0) break;
    }
    out.push(`<${root}: dated, not compared>`);
  }
  return out;
}

/** The tokens in which a page differs from 1.1.7's, beyond what `intended` allows. */
export function unexpectedDifferences(route, siteHtml, html117) {
  const allowed = intended[route] ?? {};
  const options = { anchors: allowed.anchors ?? true };
  let site = pageTokens(siteHtml, options);
  let old = pageTokens(allowed.lineEndings ? html117.replace(/\r\n/g, '\n') : html117, options);
  if (allowed.dated && markedToday(siteHtml) !== markedToday(html117)) {
    site = dated(site, allowed.dated);
    old = dated(old, allowed.dated);
  }
  const differences = [];
  for (let i = 0; i < Math.max(site.length, old.length); i++) {
    if (site[i] === old[i]) continue;
    if ((allowed.tokens ?? []).some(start => String(old[i]).startsWith(start))) continue;
    differences.push(`#${i} site: ${String(site[i]).slice(0, 120)} | 1.1.7: ${String(old[i]).slice(0, 120)}`);
  }
  return differences;
}
