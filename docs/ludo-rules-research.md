# Ludo rules research and implementation

The rules are original Kotlin implementations of game mechanics, not copied source code or rulebook prose. Existing Chogan-derived code retains its MIT attribution; new contributions use GPL-3.0-only.

## References

- Funskool India, printed Ludo instructions (2018): https://funskoolindia.com/wp-content/uploads/2024/09/Ludo_Instructions.pdf
- Traditional Games Federation of India, Ludo: https://www.traditionalgamesindia.com/games-list/ludo/
- Lotus Ludo, rule guide: https://lotusludo.com/guides/ludo-rules
- LudoTalk, variant overview: https://ludotalk.com/learn/ludo-rules/

These sources differ on entry distance, starting player, bonus rolls and blocks. No single rulebook is treated as universal.

## Project rules

All modes use a clockwise 52-cell track, eight safe cells (four entries and four stars), private lanes, exact finishing, one die and 2–4 seats. Four-token full and two-token quick games are supported. The third consecutive six is discarded. A six places one yard token on its entry cell or moves one active token six steps. Captures occur only at the destination. The winner is the first to finish all their tokens.

| Rule | Chogan | FOSS classic | Traditional (FOSS) |
| --- | --- | --- | --- |
| Starting seat | First seat (chosen colour; red by default) | Uniform random | Uniform random |
| Usable six bonus | Yes | Yes | Yes |
| Unusable six bonus | No | Yes | No |
| Capture/finish bonus | Yes | No | No |
| Ordinary shared square with two+ same-colour pieces | Stack, capturable | Stack, capturable | Opponent cannot land or pass |
| Safe square stacks | Shared, protected | Shared, protected | Shared, protected; no blockade |

Traditional mode is a project-defined synthesis, not an exact reproduction of any publisher's edition. A blockade may be broken by moving one of its pieces; friendly pieces can pass or join it. The private lane cannot contain opposing blockades. No capture prerequisite for entering home, split rolls, moving blocks together, or team play is introduced. First-player selection and entry behavior retain the existing design. The variant is serialized by its enum name so prior saved games retain their original rules.

Legal moves, the AI, and rendering use the same blockade calculation. Human token selection exposes all legal pieces, while AI may deduplicate equivalent positions. Dice outcomes remain independent of rules and UI.

## Verification

TraditionalRulesTest covers blocking, safe stacks, old variants, token selection, triple sixes, no-move sixes and home entry. The Android build and JVM tests still require execution in a configured SDK/Gradle environment. No new runtime dependency is introduced.
