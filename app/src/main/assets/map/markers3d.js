/* Iconos 3D minimalistas del marcador: grafito pulido, cristal y acento teal. */
(function () {
    'use strict';
    window.NvMarkerIcons = {
        transit: `
<svg viewBox="0 0 100 88" aria-hidden="true">
<defs>
<linearGradient id="nv3t-body" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#0a2748"/><stop offset="0.22" stop-color="#2b73bd"/><stop offset="0.48" stop-color="#8dc6f5"/><stop offset="0.72" stop-color="#2f7cc4"/><stop offset="1" stop-color="#0b2b4f"/></linearGradient>
<linearGradient id="nv3t-side" x1="0" y1="0" x2="1" y2="0.3"><stop offset="0" stop-color="#134a84"/><stop offset="0.55" stop-color="#0f3c6c"/><stop offset="1" stop-color="#082445"/></linearGradient>
<linearGradient id="nv3t-roof" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#b9dcfa"/><stop offset="0.45" stop-color="#5a8fbd"/><stop offset="1" stop-color="#23496f"/></linearGradient>
<linearGradient id="nv3t-glass" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#b3d9fa"/><stop offset="0.45" stop-color="#315b86"/><stop offset="1" stop-color="#081827"/></linearGradient>
<linearGradient id="nv3t-stripe" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#ff9a80"/><stop offset="1" stop-color="#e8553e"/></linearGradient>
<radialGradient id="nv3t-lamp" cx="0.5" cy="0.45" r="0.6"><stop offset="0" stop-color="#ffffff"/><stop offset="0.55" stop-color="#ffe9a8"/><stop offset="1" stop-color="#d99624"/></radialGradient>
<linearGradient id="nv3t-hub" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#a9bfd8"/><stop offset="1" stop-color="#3e536c"/></linearGradient>
<radialGradient id="nv3t-shadow" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#020617" stop-opacity="0.58"/><stop offset="1" stop-color="#020617" stop-opacity="0"/></radialGradient>
</defs>
<ellipse cx="50" cy="80.5" rx="43" ry="7" fill="url(#nv3t-shadow)"/>
<path d="M54 19 L87 26 C91 27 93 30 93 34 L93 68 C93 72 91 75 87 76 L54 81 Z" fill="url(#nv3t-side)" stroke="#071a31" stroke-width="0.9"/>
<path d="M57 16 L87 22.5 C91 23.5 93 26 93 30 L93 34 L54 24 Z" fill="url(#nv3t-roof)" stroke="#0a2038" stroke-width="0.8"/>
<path d="M58 29 L66 30.5 L66 45.5 L58 46.5 Z" fill="url(#nv3t-glass)" stroke="#0b1d31" stroke-width="0.6"/>
<path d="M68.5 31 L76.5 32.5 L76.5 46.5 L68.5 45.8 Z" fill="url(#nv3t-glass)" stroke="#0b1d31" stroke-width="0.6"/>
<path d="M79 32.8 L87 34.3 L87 47.5 L79 46.8 Z" fill="url(#nv3t-glass)" stroke="#0b1d31" stroke-width="0.6"/>
<path d="M60 31 L62.5 31.5 L59.5 44 L58 43.8 Z" fill="#ffffff" opacity="0.18"/>
<path d="M70.5 33 L72.8 33.4 L70 44.8 L68.8 44.7 Z" fill="#ffffff" opacity="0.15"/>
<path d="M81 34.6 L83.2 35 L80.5 46 L79.3 45.9 Z" fill="#ffffff" opacity="0.13"/>
<path d="M56 51 L93 53 L93 58 L56 57.5 Z" fill="url(#nv3t-stripe)"/>
<rect x="58.5" y="60.5" width="7.5" height="5.5" rx="1.6" fill="#0a1728" stroke="#3a5a7c" stroke-opacity="0.5" stroke-width="0.5"/>
<rect x="71" y="61.2" width="7.5" height="5.5" rx="1.6" fill="#0a1728" stroke="#3a5a7c" stroke-opacity="0.5" stroke-width="0.5"/>
<path d="M59.5 17.4 L86 23.4" fill="none" stroke="#ffffff" stroke-opacity="0.35" stroke-width="1" stroke-linecap="round"/>
<path d="M62 27 L62 66" fill="none" stroke="#ffffff" stroke-opacity="0.11" stroke-width="0.9"/>
<rect x="64" y="65" width="13.5" height="15.5" rx="6.4" fill="#070d16"/>
<rect x="66.3" y="67.4" width="9" height="11" rx="4.2" fill="#162334" opacity="0.85"/>
<circle cx="70.8" cy="72.8" r="4" fill="url(#nv3t-hub)" stroke="#0a131f" stroke-width="0.7"/>
<circle cx="70.8" cy="72.8" r="1.5" fill="#0b1522"/>
<rect x="84" y="65.5" width="12.5" height="14.5" rx="6" fill="#070d16"/>
<circle cx="90.2" cy="72.8" r="3.7" fill="url(#nv3t-hub)" stroke="#0a131f" stroke-width="0.7"/>
<circle cx="90.2" cy="72.8" r="1.4" fill="#0b1522"/>
<rect x="9.5" y="14" width="48" height="65" rx="11" fill="url(#nv3t-body)" stroke="#08233f" stroke-width="1"/>
<path d="M15 16.5 C18 13.4 23 12 29 12 L40 12 C46 12 51 13.6 53 16.8 L52 20 L14 20 Z" fill="url(#nv3t-roof)" opacity="0.95"/>
<rect x="16" y="15.4" width="35" height="5" rx="2" fill="#0b1a2b"/>
<rect x="19" y="16.7" width="27.5" height="2.4" rx="1.1" fill="#ffd166"/>
<path d="M22 17.7 H43" stroke="#fff4c4" stroke-opacity="0.6" stroke-width="0.7" stroke-linecap="round"/>
<rect x="15" y="22" width="37" height="25" rx="5.5" fill="url(#nv3t-glass)" stroke="#081a2c" stroke-width="0.8"/>
<path d="M18.5 24.5 L27 24.5 L21.5 44.5 L17 44.5 Z" fill="#ffffff" opacity="0.22"/>
<path d="M30 24.5 L33.5 24.5 L28 44.5 L25.5 44.5 Z" fill="#ffffff" opacity="0.14"/>
<path d="M33.4 22 L33.4 47" stroke="#0a1e33" stroke-width="0.9" opacity="0.75"/>
<path d="M17 24 C24 22.4 42 22.4 50 24" fill="none" stroke="#d6edff" stroke-opacity="0.5" stroke-width="1" stroke-linecap="round"/>
<rect x="9" y="51" width="49" height="4.6" rx="2.2" fill="url(#nv3t-stripe)"/>
<rect x="13.5" y="58.5" width="11" height="6.6" rx="3" fill="url(#nv3t-lamp)" stroke="#8a6a1e" stroke-width="0.6"/>
<rect x="41.5" y="58.5" width="11" height="6.6" rx="3" fill="url(#nv3t-lamp)" stroke="#8a6a1e" stroke-width="0.6"/>
<rect x="26.5" y="59.5" width="12" height="5" rx="1.6" fill="#0a192a"/>
<path d="M28.5 61 H36.5 M28.5 63 H36.5" stroke="#5a7694" stroke-opacity="0.65" stroke-width="1" stroke-linecap="round"/>
<path d="M11 70 H56 C57 70 58 71.3 58 73.4 L58 75 C58 77.8 56 79.5 53 79.5 H18 C14 79.5 11 77.4 11 74.2 Z" fill="#0a1929" stroke="#06121f" stroke-width="0.8"/>
<path d="M16 72.2 H52" stroke="#8fb5d8" stroke-opacity="0.35" stroke-width="1.1" stroke-linecap="round"/>
<path d="M7 29 L12 30.5" stroke="#081a2c" stroke-width="1.6" stroke-linecap="round"/>
<rect x="4" y="26.2" width="4.6" height="7.6" rx="2.2" fill="#0d2137" stroke="#06121f" stroke-width="0.6"/>
<path d="M59 29 L64 29.6" stroke="#081a2c" stroke-width="1.6" stroke-linecap="round"/>
<rect x="62" y="26" width="5" height="7.8" rx="2.3" fill="#0d2137" stroke="#06121f" stroke-width="0.6"/>
<path d="M13 18.5 C18 15.5 27 15 34 15" fill="none" stroke="#e7f5ff" stroke-opacity="0.42" stroke-width="1.1" stroke-linecap="round"/>
</svg>`,
        car: `
<svg viewBox="0 0 80 112" aria-hidden="true">
<defs>
<linearGradient id="nv3c-body" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#0e1927"/><stop offset="0.14" stop-color="#567aa3"/><stop offset="0.34" stop-color="#b6d3f1"/><stop offset="0.54" stop-color="#567ba4"/><stop offset="0.8" stop-color="#2c4564"/><stop offset="1" stop-color="#0e1927"/></linearGradient>
<linearGradient id="nv3c-roof" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#2a415d"/><stop offset="0.4" stop-color="#678eb9"/><stop offset="0.72" stop-color="#324e6d"/><stop offset="1" stop-color="#131f30"/></linearGradient>
<linearGradient id="nv3c-glass" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#6f9dcc"/><stop offset="0.45" stop-color="#1b314b"/><stop offset="1" stop-color="#060c16"/></linearGradient>
<linearGradient id="nv3c-tail" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#a11c1c"/><stop offset="0.5" stop-color="#ff7466"/><stop offset="1" stop-color="#a11c1c"/></linearGradient>
<radialGradient id="nv3c-shadow" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#020617" stop-opacity="0.62"/><stop offset="1" stop-color="#020617" stop-opacity="0"/></radialGradient>
</defs>
<ellipse cx="40" cy="101" rx="32" ry="8" fill="url(#nv3c-shadow)"/>
<rect x="8" y="71" width="13.5" height="26" rx="5.5" fill="#04080e"/>
<rect x="58.5" y="71" width="13.5" height="26" rx="5.5" fill="#04080e"/>
<rect x="10.6" y="76.5" width="8" height="16" rx="4" fill="#1a2638" opacity="0.75"/>
<rect x="61.4" y="76.5" width="8" height="16" rx="4" fill="#1a2638" opacity="0.75"/>
<path d="M19 61 C23.5 56.5 56.5 56.5 61 61 L67.5 87 C68.6 94 63.6 98.5 55.5 99.5 L24.5 99.5 C16.4 98.5 11.4 94 12.5 87 Z" fill="#04090f"/>
<path d="M20.5 59 C25.5 54.8 54.5 54.8 59.5 59 L65.5 86 C66.4 92 62 96.2 55 97.2 L25 97.2 C18 96.2 13.6 92 14.5 86 Z" fill="url(#nv3c-body)" stroke="#050a12" stroke-width="1"/>
<path d="M24.5 42.5 C30.5 38.8 49.5 38.8 55.5 42.5 L60 58.6 C54 54.8 26 54.8 20 58.6 Z" fill="url(#nv3c-roof)" stroke="#07111d" stroke-width="0.9"/>
<path d="M26.5 44.6 C32 42.2 48 42.2 53.5 44.6 L56 53 C50 50.6 30 50.6 24 53 Z" fill="url(#nv3c-glass)" stroke="#050a12" stroke-width="0.8"/>
<path d="M28.5 46 L37 44.6 L33 51.2 L26.4 51.5 Z" fill="#dff2ff" opacity="0.2"/>
<path d="M28.6 29.8 C34.6 26.8 45.4 26.8 51.4 29.8 L54.8 43.2 C48.6 40.2 31.4 40.2 25.2 43.2 Z" fill="url(#nv3c-roof)" stroke="#07111d" stroke-width="0.9"/>
<path d="M31 30.6 C36 28.6 44 28.6 49 30.6" fill="none" stroke="#cfe5ff" stroke-opacity="0.4" stroke-width="1.1" stroke-linecap="round"/>
<path d="M27 30.2 L20 40 M53 30.2 L60 40" stroke="#0b1624" stroke-width="1.7" stroke-linecap="round"/>
<path d="M23.5 40.2 L16 38.4 C14.3 38.2 14 41 15.6 41.6 L23 43.4 Z" fill="url(#nv3c-roof)" stroke="#050a12" stroke-width="0.6"/>
<path d="M56.5 40.2 L64 38.4 C65.7 38.2 66 41 64.4 41.6 L57 43.4 Z" fill="url(#nv3c-roof)" stroke="#050a12" stroke-width="0.6"/>
<path d="M17 63.8 C21 62 27 61.6 31 62.2 L30.4 67.8 C25.6 67.4 20.4 68.2 17.4 69.8 Z" fill="url(#nv3c-tail)"/>
<path d="M63 63.8 C59 62 53 61.6 49 62.2 L49.6 67.8 C54.4 67.4 59.6 68.2 62.6 69.8 Z" fill="url(#nv3c-tail)"/>
<path d="M19 64.8 C22 63.6 25 63.4 27.5 63.6" fill="none" stroke="#fff0f0" stroke-opacity="0.8" stroke-width="1.2" stroke-linecap="round"/>
<path d="M61 64.8 C58 63.6 55 63.4 52.5 63.6" fill="none" stroke="#fff0f0" stroke-opacity="0.8" stroke-width="1.2" stroke-linecap="round"/>
<path d="M23 64.6 L25.5 64.2 M56.8 64.6 L54.4 64.2" fill="none" stroke="#ff8a7a" stroke-opacity="0.75" stroke-width="2.2" stroke-linecap="round"/>
<path d="M33 65 H47" stroke="#ff5c5c" stroke-opacity="0.5" stroke-width="1.6" stroke-linecap="round"/>
<rect x="33.5" y="73.5" width="13" height="6.6" rx="1.4" fill="#0b1524" stroke="#5d7898" stroke-opacity="0.55" stroke-width="0.7"/>
<path d="M35.8 76.8 H44.2" stroke="#cfe5ff" stroke-opacity="0.35" stroke-width="1.2" stroke-linecap="round"/>
<path d="M19 85.5 C27 87.8 53 87.8 61 85.5 L59.4 92.2 C51 94.4 29 94.4 20.6 92.2 Z" fill="#0a121d" opacity="0.88"/>
<path d="M26.5 91.8 H32.5 M47.5 91.8 H53.5" stroke="#6b7f97" stroke-opacity="0.6" stroke-width="1.6" stroke-linecap="round"/>
<path d="M22 61.4 C27 58.8 53 58.8 58 61.4" fill="none" stroke="#ffffff" stroke-opacity="0.34" stroke-width="1.1"/>
<path d="M16.6 67.5 C15.4 74 16.6 81 19.5 86" fill="none" stroke="#cfe4ff" stroke-opacity="0.3" stroke-width="1.1" stroke-linecap="round"/>
<path d="M63.4 67.5 C64.6 74 63.4 81 60.5 86" fill="none" stroke="#0a1420" stroke-opacity="0.5" stroke-width="1.2" stroke-linecap="round"/>
<path d="M18.5 84.6 C27 87 53 87 61.5 84.6" fill="none" stroke="#03070d" stroke-opacity="0.6" stroke-width="1.4"/>
</svg>`,
        motorcycle: `
<svg viewBox="0 0 48 96" aria-hidden="true">
<defs>
<linearGradient id="nv3m-body" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#0b131f"/><stop offset="0.3" stop-color="#657d9c"/><stop offset="0.55" stop-color="#2a3c55"/><stop offset="1" stop-color="#070c14"/></linearGradient>
<linearGradient id="nv3m-jacket" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#4b5f79"/><stop offset="0.5" stop-color="#223043"/><stop offset="1" stop-color="#0a1019"/></linearGradient>
<linearGradient id="nv3m-helmet" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset="0.55" stop-color="#dbe6f2"/><stop offset="1" stop-color="#8fa3b8"/></linearGradient>
<linearGradient id="nv3m-silver" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#64748b"/><stop offset="0.45" stop-color="#e2e8f0"/><stop offset="1" stop-color="#475569"/></linearGradient>
<linearGradient id="nv3m-glass" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#31465f"/><stop offset="1" stop-color="#050a12"/></linearGradient>
<radialGradient id="nv3m-shadow" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#020617" stop-opacity="0.45"/><stop offset="1" stop-color="#020617" stop-opacity="0"/></radialGradient>
</defs>
<ellipse cx="25" cy="50" rx="17" ry="38" fill="url(#nv3m-shadow)"/>
<rect x="18.5" y="5" width="11" height="25" rx="5.5" fill="#080d15"/>
<path d="M24 9 V26" stroke="#334155" stroke-width="1.2" opacity="0.55" stroke-linecap="round"/>
<rect x="18.5" y="66" width="11" height="25" rx="5.5" fill="#080d15"/>
<path d="M24 70 V87" stroke="#334155" stroke-width="1.2" opacity="0.55" stroke-linecap="round"/>
<path d="M17 13 C17.5 7.5 20 5 24 5 C28 5 30.5 7.5 31 13 L29 14.5 C28.2 11 26.3 9.4 24 9.4 C21.7 9.4 19.8 11 19 14.5 Z" fill="url(#nv3m-body)" stroke="#050a12" stroke-width="0.6"/>
<rect x="12.5" y="62" width="4.6" height="20" rx="2.3" fill="url(#nv3m-silver)"/>
<rect x="30.9" y="62" width="4.6" height="20" rx="2.3" fill="url(#nv3m-silver)"/>
<rect x="12.5" y="77" width="4.6" height="5" rx="2" fill="#111827"/>
<rect x="30.9" y="77" width="4.6" height="5" rx="2" fill="#111827"/>
<rect x="19" y="47" width="10" height="21" rx="4" fill="#0b1320" stroke="#050a12" stroke-width="0.6"/>
<path d="M18 52 L12 52 M30 52 L36 52" stroke="#0b111a" stroke-width="2.4" stroke-linecap="round"/>
<path d="M24 66 C30 66 32.5 72 31 84 L17 84 C15.5 72 18 66 24 66 Z" fill="url(#nv3m-body)" stroke="#050a12" stroke-width="0.7"/>
<path d="M19.5 82.5 H28.5" stroke="#ff4d4d" stroke-width="2.4" stroke-linecap="round"/>
<path d="M24 28 C34 28 39 34 38.5 45 C38 53 32 57 24 57 C16 57 10 53 9.5 45 C9 34 14 28 24 28 Z" fill="url(#nv3m-body)" stroke="#050a12" stroke-width="0.8"/>
<path d="M15 35 C13 40 13.5 46 17 50" fill="none" stroke="#dff2ff" stroke-opacity="0.4" stroke-width="1.4" stroke-linecap="round"/>
<path d="M24 32 L24 54" stroke="#2dd4bf" stroke-opacity="0.55" stroke-width="1.3" stroke-linecap="round"/>
<circle cx="24" cy="33.5" r="2" fill="#0a121e" stroke="#94a3b8" stroke-width="0.6"/>
<path d="M17 27 C17 19 20 14.5 24 14.5 C28 14.5 31 19 31 27 L29 31 L19 31 Z" fill="url(#nv3m-body)" stroke="#050a12" stroke-width="0.7"/>
<path d="M20.2 19 C22 16.6 26 16.6 27.8 19 L26.8 27.6 L21.2 27.6 Z" fill="url(#nv3m-glass)" opacity="0.9"/>
<path d="M21.5 29.6 H26.5" stroke="#e6f6ff" stroke-width="2" stroke-linecap="round"/>
<path d="M7 21 Q15 25 24 24 Q33 25 41 21" fill="none" stroke="#0b111a" stroke-width="3.2" stroke-linecap="round"/>
<path d="M4.5 15 L8 19 M43.5 15 L40 19" stroke="#64748b" stroke-width="1.4" stroke-linecap="round"/>
<rect x="2.5" y="12.4" width="5" height="3.2" rx="1.6" fill="#1e293b" stroke="#64748b" stroke-width="0.5"/>
<rect x="40.5" y="12.4" width="5" height="3.2" rx="1.6" fill="#1e293b" stroke="#64748b" stroke-width="0.5"/>
<path d="M16 58 C12 60 10 65 11 70" fill="none" stroke="#1e2c3f" stroke-width="6" stroke-linecap="round"/>
<path d="M32 58 C36 60 38 65 37 70" fill="none" stroke="#162233" stroke-width="6" stroke-linecap="round"/>
<rect x="8.5" y="68" width="4.6" height="6.4" rx="2.3" fill="#070c14"/>
<rect x="34.9" y="68" width="4.6" height="6.4" rx="2.3" fill="#070c14"/>
<path d="M24 36 C32 36 37 41 37.5 50 C38 58 33 64 24 64 C15 64 10 58 10.5 50 C11 41 16 36 24 36 Z" fill="url(#nv3m-jacket)" stroke="#060b12" stroke-width="0.7"/>
<path d="M15 43 C13 47 13 52 15.5 56" fill="none" stroke="#cfe5ff" stroke-opacity="0.28" stroke-width="1.3" stroke-linecap="round"/>
<path d="M14.5 43 C10 38 9 30 9 23" fill="none" stroke="url(#nv3m-jacket)" stroke-width="5.6" stroke-linecap="round"/>
<path d="M33.5 43 C38 38 39 30 39 23" fill="none" stroke="#182436" stroke-width="5.6" stroke-linecap="round"/>
<circle cx="9" cy="22" r="2.7" fill="#0b111a"/>
<circle cx="39" cy="22" r="2.7" fill="#0b111a"/>
<circle cx="24" cy="34" r="8.2" fill="url(#nv3m-helmet)" stroke="#64748b" stroke-width="0.6"/>
<path d="M16.5 32 C17.5 28 20.5 25.8 24 25.8 C27.5 25.8 30.5 28 31.5 32 C28 30.5 20 30.5 16.5 32 Z" fill="#16283f"/>
<path d="M18.2 30.6 C19 27.8 21 26.4 23.6 26.2" fill="none" stroke="#ffffff" stroke-opacity="0.5" stroke-width="1.1" stroke-linecap="round"/>
</svg>`,
        bicycle: `
<svg viewBox="0 0 48 96" aria-hidden="true">
<defs>
<linearGradient id="nv3b-frame" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#5eead4"/><stop offset="0.5" stop-color="#14b8a6"/><stop offset="1" stop-color="#0f766e"/></linearGradient>
<linearGradient id="nv3b-jersey" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#2dd4bf"/><stop offset="0.45" stop-color="#0f766e"/><stop offset="1" stop-color="#134e4a"/></linearGradient>
<linearGradient id="nv3b-helmet" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#ffffff"/><stop offset="0.6" stop-color="#e2e8f0"/><stop offset="1" stop-color="#94a3b8"/></linearGradient>
<radialGradient id="nv3b-shadow" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#020617" stop-opacity="0.42"/><stop offset="1" stop-color="#020617" stop-opacity="0"/></radialGradient>
</defs>
<ellipse cx="25" cy="49" rx="15" ry="38" fill="url(#nv3b-shadow)"/>
<rect x="19.5" y="4" width="9" height="26" rx="4.5" fill="#0b1119"/>
<path d="M21.4 8 V26" stroke="#475569" stroke-width="1.2" opacity="0.6" stroke-linecap="round"/>
<rect x="19.5" y="66" width="9" height="26" rx="4.5" fill="#0b1119"/>
<path d="M21.4 70 V88" stroke="#475569" stroke-width="1.2" opacity="0.6" stroke-linecap="round"/>
<path d="M24 29 V59 M20.5 58 L20.5 82 M27.5 58 L27.5 82" fill="none" stroke="url(#nv3b-frame)" stroke-width="2.8" stroke-linecap="round"/>
<path d="M24 29 L16 24.5 M24 29 L32 24.5" fill="none" stroke="url(#nv3b-frame)" stroke-width="2.6" stroke-linecap="round"/>
<path d="M8 24 Q16 18.4 24 20.2 Q32 18.4 40 24" fill="none" stroke="#0b111a" stroke-width="3.4" stroke-linecap="round"/>
<path d="M6.8 23.6 L10.5 24 M37.5 24 L41.2 23.6" stroke="#0b111a" stroke-width="4.4" stroke-linecap="round"/>
<path d="M13.5 22.5 Q16 21 19 21.4 M29 21.4 Q32 21 34.5 22.5" fill="none" stroke="#94a3b8" stroke-width="1.1" stroke-linecap="round"/>
<rect x="20" y="58" width="8" height="11" rx="4" fill="#0a111c" stroke="#1e293b" stroke-width="0.6"/>
<path d="M21.2 60 H26.8" stroke="#475569" stroke-width="0.9" stroke-linecap="round"/>
<path d="M24 60 L15 62.5 M24 60 L33 62.5" stroke="#cbd5e1" stroke-width="2" stroke-linecap="round"/>
<rect x="10.8" y="60.4" width="5.4" height="3.4" rx="1.2" fill="#0b111a"/>
<rect x="31.8" y="60.4" width="5.4" height="3.4" rx="1.2" fill="#0b111a"/>
<path d="M18.5 53 C15.5 56 14 59.5 13.6 62" fill="none" stroke="#1e2c3f" stroke-width="5.8" stroke-linecap="round"/>
<path d="M29.5 53 C32.5 55.5 33.8 58 34.4 60.6" fill="none" stroke="#162233" stroke-width="5.8" stroke-linecap="round"/>
<ellipse cx="13.6" cy="62.8" rx="4.4" ry="2.3" fill="#070c14"/>
<ellipse cx="34.4" cy="62.8" rx="4.4" ry="2.3" fill="#070c14"/>
<path d="M24 31 C32 31 36 36 35.5 45 L35 54 C32 57 16 57 13 54 L12.5 45 C12 36 16 31 24 31 Z" fill="url(#nv3b-jersey)" stroke="#0b3f3b" stroke-width="0.7"/>
<path d="M15.5 38 C14 42 14 47 15.8 51" fill="none" stroke="#d9fff7" stroke-opacity="0.4" stroke-width="1.3" stroke-linecap="round"/>
<path d="M18 34 C21 32.8 27 32.8 30 34" fill="none" stroke="#ccfbf1" stroke-opacity="0.35" stroke-width="1.2" stroke-linecap="round"/>
<path d="M15 37 C11 33 9.5 27 9.2 23.4" fill="none" stroke="url(#nv3b-jersey)" stroke-width="4.6" stroke-linecap="round"/>
<path d="M33 37 C37 33 38.5 27 38.8 23.4" fill="none" stroke="#155e59" stroke-width="4.6" stroke-linecap="round"/>
<circle cx="9.2" cy="22.8" r="2.3" fill="#111827"/>
<circle cx="38.8" cy="22.8" r="2.3" fill="#111827"/>
<circle cx="24" cy="27" r="6.8" fill="url(#nv3b-helmet)" stroke="#64748b" stroke-width="0.6"/>
<path d="M24 21 V31 M19 24.5 Q24 22.5 29 24.5 M19.5 29.5 Q24 28 28.5 29.5" fill="none" stroke="#0f766e" stroke-width="1.2" stroke-linecap="round" opacity="0.7"/>
<ellipse cx="24" cy="29.6" rx="4.4" ry="1.5" fill="#16283f"/>
<path d="M19 25.2 C20 22.8 21.8 21.6 24 21.4" fill="none" stroke="#ffffff" stroke-opacity="0.55" stroke-width="1.1" stroke-linecap="round"/>
</svg>`,
        person: `
<svg viewBox="0 0 48 68" aria-hidden="true">
<defs>
<linearGradient id="nv3p-jacket" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#5eead4"/><stop offset="0.45" stop-color="#0f766e"/><stop offset="1" stop-color="#083f3c"/></linearGradient>
<linearGradient id="nv3p-arm" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#2bb8a8"/><stop offset="1" stop-color="#0a5654"/></linearGradient>
<linearGradient id="nv3p-armback" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0f6f6a"/><stop offset="1" stop-color="#073a39"/></linearGradient>
<linearGradient id="nv3p-pants" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#3b4d66"/><stop offset="1" stop-color="#141d2b"/></linearGradient>
<linearGradient id="nv3p-pantsback" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#26364c"/><stop offset="1" stop-color="#0d1420"/></linearGradient>
<linearGradient id="nv3p-shoe" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#33445c"/><stop offset="1" stop-color="#0a111c"/></linearGradient>
<radialGradient id="nv3p-skin" cx="0.36" cy="0.3" r="0.85"><stop offset="0" stop-color="#ffe2c4"/><stop offset="0.62" stop-color="#efb88f"/><stop offset="1" stop-color="#c98a60"/></radialGradient>
<linearGradient id="nv3p-hair" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#3f332e"/><stop offset="1" stop-color="#1b1412"/></linearGradient>
<radialGradient id="nv3p-shadow" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#020617" stop-opacity="0.4"/><stop offset="1" stop-color="#020617" stop-opacity="0"/></radialGradient>
</defs>
<ellipse cx="23" cy="64.6" rx="13" ry="3.4" fill="url(#nv3p-shadow)"/>
<g class="nv-walker__arm nv-walker__arm--back">
<rect x="28.8" y="23.6" width="6.6" height="16" rx="3.3" fill="url(#nv3p-armback)" stroke="#052e2c" stroke-width="0.6"/>
<circle cx="32.1" cy="40" r="3" fill="#d9976f"/>
</g>
<g class="nv-walker__leg nv-walker__leg--back">
<rect x="25.2" y="38" width="8.2" height="13" rx="4" fill="url(#nv3p-pantsback)" stroke="#070d16" stroke-width="0.6"/>
<g class="nv-walker__shin nv-walker__shin--back">
<rect x="26.4" y="48.4" width="6.4" height="11.4" rx="3.2" fill="url(#nv3p-pantsback)" stroke="#070d16" stroke-width="0.6"/>
<ellipse cx="29.2" cy="60.4" rx="5.5" ry="2.7" fill="#0a111c"/>
</g>
</g>
<g class="nv-walker__leg nv-walker__leg--front">
<rect x="13.2" y="38" width="8.4" height="13" rx="4.2" fill="url(#nv3p-pants)" stroke="#0a121f" stroke-width="0.6"/>
<g class="nv-walker__shin nv-walker__shin--front">
<rect x="14.4" y="48.4" width="6.6" height="11.8" rx="3.3" fill="url(#nv3p-pants)" stroke="#0a121f" stroke-width="0.6"/>
<ellipse cx="17.2" cy="60.9" rx="5.8" ry="2.9" fill="url(#nv3p-shoe)" stroke="#050a12" stroke-width="0.5"/>
<path d="M14.4 60.1 Q17.2 59.1 20.2 60" fill="none" stroke="#cbd5e1" stroke-opacity="0.55" stroke-width="0.9"/>
</g>
</g>
<path d="M11.5 23 C12 18.5 15.8 16.2 24 16.2 C32.2 16.2 36 18.5 36.5 23 L35.2 43.5 C30 45.4 18 45.4 12.8 43.5 Z" fill="url(#nv3p-jacket)" stroke="#052e2c" stroke-width="0.8"/>
<path d="M14.6 20 C13.6 26 13.4 34 14.6 41" fill="none" stroke="#b8fff4" stroke-opacity="0.32" stroke-width="1.4" stroke-linecap="round"/>
<path d="M24 18 V43.5" stroke="#053d3b" stroke-opacity="0.45" stroke-width="0.8"/>
<path d="M16.5 17.5 C15.2 24 15.4 31 16.8 38 M31.5 17.5 C32.8 24 32.6 31 31.2 38" fill="none" stroke="#063f3c" stroke-opacity="0.5" stroke-width="1.8" stroke-linecap="round"/>
<path d="M17 15.2 Q24 19.2 31 15.2 L32 18.2 Q24 22.4 16 18.2 Z" fill="#0b5b57" stroke="#052e2c" stroke-width="0.6"/>
<path d="M34.5 22 C35.6 28 35.4 36 34.2 42" fill="none" stroke="#031f1e" stroke-opacity="0.45" stroke-width="1.6" stroke-linecap="round"/>
<g class="nv-walker__arm nv-walker__arm--front">
<rect x="9" y="24" width="6.8" height="16.5" rx="3.4" fill="url(#nv3p-arm)" stroke="#052e2c" stroke-width="0.6"/>
<path d="M9.6 36.8 H15.2" stroke="#effffd" stroke-opacity="0.3" stroke-width="0.9"/>
<circle cx="12.4" cy="40.8" r="3.1" fill="url(#nv3p-skin)" stroke="#b07a55" stroke-width="0.5"/>
</g>
<rect x="21.5" y="13.4" width="5" height="4.2" rx="2" fill="#d9976f"/>
<circle cx="15.7" cy="11.2" r="1.6" fill="#e3a37a"/>
<circle cx="32.3" cy="11.2" r="1.6" fill="#e3a37a"/>
<circle cx="24" cy="10.2" r="8" fill="url(#nv3p-skin)" stroke="#b07a55" stroke-width="0.7"/>
<path d="M16 9.6 C16.2 3.8 20 1.2 24 1.2 C28.2 1.2 31.8 3.8 32 9.6 C29.8 6.8 27.2 5.6 24 5.6 C20.8 5.6 18.2 6.8 16 9.6 Z" fill="url(#nv3p-hair)"/>
<path d="M18.2 5.8 C19.8 3.6 21.8 2.4 24 2.2" fill="none" stroke="#ffffff" stroke-opacity="0.22" stroke-width="1.1" stroke-linecap="round"/>
<path d="M27.5 13.4 Q24 15.4 20.5 13.4" fill="none" stroke="#a86a45" stroke-opacity="0.35" stroke-width="0.9" stroke-linecap="round"/>
</svg>`
    };
})();
