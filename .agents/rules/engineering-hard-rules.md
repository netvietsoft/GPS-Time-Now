# Engineering & Architecture Hard Rules Adapter (`.agents/rules/engineering-hard-rules.md`)

1. Always enforce [`AGENTS.md` (Workspace Root Anti-Vibe-Code Hard Law)](file:///E:/Decompiler/APP/IMAGE/Timemark/AGENTS.md), [`Docs/rules.md` Section 6](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/Docs/rules.md), and [`AGENTS.md` Hard Laws #25–#29](file:///E:/Decompiler/APP/IMAGE/Timemark/CONVERT/WORKTREE1/AGENTS.md).
2. Hard size caps on all Android/Backend source files: file `<= 500` lines (target `<= 350`), method `<= 80` lines (target `<= 40`), nesting `<= 3` levels. Never add new features inline into existing monoliths (`OriginalDialogs.java`, `MainActivity.java`, `WatermarkModel.java`).
3. Mandatory **Pre-Edit Architecture & Refactor Gate**: Before implementing new features or multi-file changes, inspect architectural health of the target module and explicitly report P0/P1/P2 refactor items to the user whenever technical debt or hard-law violations are encountered.
