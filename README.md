# MudahFieldEditor

Android-native editor for Final Fantasy VII PC field dialogue in flevel.lgp.

## Workflow

1. Open the original flevel.lgp and read its index.
2. Select a field to inspect and edit manually, or import TXT files in bulk.
3. TXT filenames must match the LGP entry name, for example ancnt1.txt.
4. Each dialog block starts with ---TEXT000---; TEXT000 maps to the first dialog, TEXT001 to the second, and so on.
5. A blank translation is treated as unchanged. Missing blocks are allowed.
6. Build a new flevel.lgp. The source archive is never overwritten by the editor.

TXT imports are checked for supported characters, control-code syntax, and the original {CHOICE} count/line positions before they are staged. A malformed token, unsupported character, or incompatible choice layout stops the import with the relevant TEXT number.

## FF7 PC field text tokens

### Text and special glyphs

- {CHOICE}, {TAB}, {NEW} (must eventually be followed by a newline; text between {NEW} and that newline is treated as a note and ignored)
- {CLOUD}, {BARRET}, {TIFA}, {AERITH}/{AERIS}, {RED XIII}, {YUFFIE}, {CAIT SITH}, {VINCENT}, {CID}
- {PARTY #1}, {PARTY #2}, {PARTY #3}
- {NOTHING}
- Button glyphs: 〇, △, ☐, ✕ (aliases: {CIRCLE}, {TRIANGLE}, {SQUARE}, {CROSS})

### FF7 PC control opcodes

- Colors/effects: {GRAY}, {BLUE}, {RED}, {PURPLE}, {GREEN}, {CYAN}, {YELLOW}, {WHITE}, {FLASH}, {RAINBOW}
- Confirmation and timing: {OK}, {WAIT n}
- Dynamic memory text: {MEM1}, {MEM2}, {MEM3 OOOO LLLL}
- {STR OOOO LLLL} is retained as a compatibility alias for MEM3.
- {MAX} toggles maximum character spacing.

Command names are case-insensitive. Raw-byte tokens {XX} and raw FE-prefixed opcodes {FE XX} are available for inspection and carefully verified special cases. A lone {FE} is invalid; {FF} is forbidden because it terminates a dialog.

Escape literal characters with \{, \}, \\, and \#.

## Intentionally unsupported

- Unknown brace commands are rejected instead of being silently converted to text.
- {POS ...}, touphScript window/question directives such as #xwlt, #s, and #o are not text-byte opcodes; they require field-script/window changes and are outside this text-only writer. Escape a literal leading hash with \#.
- PS1-specific command labels such as {NUM}, {HEX}, {SCROLL}, {RNUM}, and {FIXED} are not mapped to PC opcodes.

## Validation

The app validates rebuilt field data, re-reads the resulting field/dialog table, rebuilds the LGP archive, checks all entries and preserved payloads, and verifies the saved archive by size and SHA-256. Unit tests cover every single-byte value, every FE opcode byte, PC control opcodes, escape handling, and lossless raw-token round trips.
