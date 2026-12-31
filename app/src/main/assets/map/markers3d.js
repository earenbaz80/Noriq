/* Iconos 3D minimalistas del marcador: grafito pulido, cristal y acento teal. */
(function () {
    'use strict';
    window.NvMarkerIcons = {
        car: `
<svg viewBox="0 0 64 96" aria-hidden="true">
<defs>
<linearGradient id="nv3c-body" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#0a1320"/><stop offset="0.16" stop-color="#4e6889"/><stop offset="0.38" stop-color="#7d9ec4"/><stop offset="0.56" stop-color="#31465f"/><stop offset="0.82" stop-color="#131f31"/><stop offset="1" stop-color="#070d16"/></linearGradient>
<linearGradient id="nv3c-roof" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#22344b"/><stop offset="0.4" stop-color="#314964"/><stop offset="0.7" stop-color="#152335"/><stop offset="1" stop-color="#0a121e"/></linearGradient>
<linearGradient id="nv3c-glass" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#27425f"/><stop offset="0.42" stop-color="#0e1a2b"/><stop offset="1" stop-color="#050a12"/></linearGradient>
<linearGradient id="nv3c-light" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#ffffff"/><stop offset="0.5" stop-color="#c8e8ff"/><stop offset="1" stop-color="#ffffff"/></linearGradient>
<linearGradient id="nv3c-tail" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#7f1d1d"/><stop offset="0.5" stop-color="#ff4d4d"/><stop offset="1" stop-color="#7f1d1d"/></linearGradient>
<radialGradient id="nv3c-shadow" cx="0.5" cy="0.5" r="0.5"><stop offset="0" stop-color="#020617" stop-opacity="0.55"/><stop offset="1" stop-color="#020617" stop-opacity="0"/></radialGradient>
</defs>
<ellipse cx="33" cy="79" rx="25" ry="12" fill="url(#nv3c-shadow)"/>
<rect x="7" y="21" width="6.4" height="14" rx="3.2" fill="#060b13"/>
<rect x="50.6" y="21" width="6.4" height="14" rx="3.2" fill="#060b13"/>
<rect x="7" y="60" width="6.4" height="14" rx="3.2" fill="#060b13"/>
<rect x="50.6" y="60" width="6.4" height="14" rx="3.2" fill="#060b13"/>
<path d="M32 10 C42.5 10 50 13 51.2 22 L53.4 67 C53.8 79.5 46.5 90 32 90 C17.5 90 10.2 79.5 10.6 67 L12.8 22 C14 13 21.5 10 32 10 Z" fill="#04080f"/>
<path d="M32 8 C42 8 49 11 50.1 20 L52.2 65.5 C52.6 77.5 45.5 87.5 32 87.5 C18.5 87.5 11.4 77.5 11.8 65.5 L13.9 20 C15 11 22 8 32 8 Z" fill="url(#nv3c-body)" stroke="#050a12" stroke-width="0.9"/>
<path d="M19 13.5 C15.8 23 15.2 44 15.6 63 C15.9 72 18 79 22.5 83" fill="none" stroke="#d7e9ff" stroke-opacity="0.5" stroke-width="1.2" stroke-linecap="round"/>
<path d="M20 14.5 C23.5 20.5 27.2 23.8 32 24.8" fill="none" stroke="#050b14" stroke-opacity="0.5" stroke-width="1"/>
<path d="M44 14.5 C40.5 20.5 36.8 23.8 32 24.8" fill="none" stroke="#050b14" stroke-opacity="0.5" stroke-width="1"/>
<path d="M32 11 L32 23.5" stroke="#ffffff" stroke-opacity="0.25" stroke-width="1" stroke-linecap="round"/>
<path d="M13.8 30 L6 28.6 C4.4 28.4 4.2 31.2 5.8 31.6 L13.6 33.8 Z" fill="url(#nv3c-roof)" stroke="#050a12" stroke-width="0.6"/>
<path d="M50.2 30 L58 28.6 C59.6 28.4 59.8 31.2 58.2 31.6 L50.4 33.8 Z" fill="url(#nv3c-roof)" stroke="#050a12" stroke-width="0.6"/>
<path d="M15 13 C20.5 10.2 43.5 10.2 49 13 L47.6 16 C42 13.8 22 13.8 16.4 16 Z" fill="url(#nv3c-light)" opacity="0.95"/>
<path d="M14.5 12.3 C20.5 9.3 43.5 9.3 49.5 12.3" fill="none" stroke="#d8f1ff" stroke-opacity="0.32" stroke-width="2" stroke-linecap="round"/>
<rect x="28.5" y="12.6" width="7" height="2.2" rx="1.1" fill="#0b1624"/>
<path d="M20 29.5 C25.5 26.4 38.5 26.4 44 29.5 L42.2 40 C36.8 37.6 27.2 37.6 21.8 40 Z" fill="url(#nv3c-glass)" stroke="#060c16" stroke-width="0.8"/>
<path d="M22.8 30.2 L31 28.4 L26.6 38.6 L22.1 38.8 Z" fill="#dff2ff" opacity="0.2"/>
<path d="M18.6 41.5 L21.4 40.4 L22.2 51.6 L19.2 51.8 Z" fill="#0a1422"/>
<path d="M45.4 41.5 L42.6 40.4 L41.8 51.6 L44.8 51.8 Z" fill="#0a1422"/>
<path d="M21.8 40 C27.2 37.6 36.8 37.6 42.2 40 L42.8 51.8 C38.2 54.2 25.8 54.2 21.2 51.8 Z" fill="url(#nv3c-roof)" stroke="#07111d" stroke-width="0.8"/>
<path d="M24.6 42.2 C29 40.8 35 40.8 39.4 42.2" fill="none" stroke="#cfe5ff" stroke-opacity="0.35" stroke-width="1" stroke-linecap="round"/>
<path d="M32 41 L32 53" stroke="#ffffff" stroke-opacity="0.12" stroke-width="0.8"/>
<path d="M21.4 55.6 C26 54 38 54 42.6 55.6 L41.4 64 C36.6 66 27.4 66 22.6 64 Z" fill="url(#nv3c-glass)" stroke="#060c16" stroke-width="0.8"/>
<path d="M24 57.2 L30.8 56 L27.4 64.6 L23.6 64 Z" fill="#dff2ff" opacity="0.16"/>
<path d="M19 68.5 C23.5 71 40.5 71 45 68.5" fill="none" stroke="#d7e9ff" stroke-opacity="0.22" stroke-width="1" stroke-linecap="round"/>
<path d="M15.8 76.8 C21 79.4 43 79.4 48.2 76.8 L47 74.6 C42 76.8 22 76.8 17 74.6 Z" fill="url(#nv3c-tail)" opacity="0.95"/>
<path d="M16 83 C22 85.5 42 85.5 48 83" fill="none" stroke="#050a12" stroke-opacity="0.5" stroke-width="1.4" stroke-linecap="round"/>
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
