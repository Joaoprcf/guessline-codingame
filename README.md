# Guessline — CodinGame Referee & Viewer

Official [CodinGame Game Engine](https://github.com/CodinGame/codingame-game-engine) referee, viewer, and test suite for **Guessline** v2.0.0, a two-player hidden-information board game by João Ferreira (`ja_fica`).

- **CodinGame Contribution:** [Guessline](https://www.codingame.com/contribute/view/159869dcdcdab8fcf43d72f81abbdcb72c42bd)
- **Official Rules & Proof Archive:** [Zenodo DOI 10.5281/zenodo.25418933](https://doi.org/10.5281/zenodo.25418933)
- **Video Walkthrough:** [YouTube](https://youtu.be/6FhXYBfZ4t8)

> League boss scripts (`config/level1/Boss.py` and `config/level2/Boss.py`) are intentionally excluded from this public repository.

## Project Layout

- `src/main/java/com/codingame/game/Referee.java` — CodinGame SDK lifecycle, turn I/O, timing, and disqualification handling.
- `src/main/java/com/codingame/game/GameEngine.java` — Authoritative v2.0.0 rules engine (M1 opening, hidden line clues, direction-switch shield, 3-hit sealed captures, Cross-Heal, 1-turn Protected Line, Dead-Board Draw, immobilization win).
- `src/main/java/com/codingame/game/GameTypes.java` — `MoveEvent` and `TurnObservation` serialization.
- `src/main/java/com/codingame/game/MoveParser.java` — Strict output validation (`<= 256` chars, `x y H|V`, message sanitization up to `32` chars).
- `src/main/java/com/codingame/game/BoardView.java`, `BoardOverlays.java`, `ViewerController.java` — 1920×1080 viewer renderer.
- `config/` — League statements (`level1/` Wood 2 `4×4`, `level2/` Wood 1 `6×6`), `config.ini`, `stub.txt`, and `welcome_en.html`.
- `tools/generate_viewer_assets.py` — Deterministic generator for viewer icon sprites (`src/main/resources/view/assets/icon_*.png`).
- `tools/generate_statement_diagrams.py` — Deterministic generator for statement diagrams (`src/main/resources/view/assets/stmt_*.png`).
- `tools/generate_cover_image.py` — Deterministic generator for the `1280×720` CodinGame cover image.

## Building & Testing Locally

Requires Java 17+ and Maven 3.8+:

```bash
mvn test
```

When `config/level1/Boss.py` and `config/level2/Boss.py` are absent (as in this public repository), boss integration tests are skipped via JUnit assumptions and `Main.java` falls back to `FirstLegalBot`. Exporting a complete CodinGame contribution zip via the local runner requires supplying your own `config/level1/Boss.py` and `config/level2/Boss.py`.

## Finite Game Length Derivation (`GameEngine.maxPlies`)

The referee passes `GameEngine.maxPlies(boardSize)` to `gameManager.setMaxTurns(...)`:

$$T(n) \le 6n^2 + 4n \left\lfloor \frac{n^2}{4} \right\rfloor$$

which evaluates to **160** turns on `4×4` and **432** turns on `6×6`:

- **Empty placements ($\le n^2$):** every square is filled at most once and never empties.
- **Captures ($\le n^2$):** every capture permanently locks its square.
- **Unhealed damaging hits ($\le 2n^2$):** each square absorbs at most 2 cracks before locking.
- **Shielded hits ($\le 2n^2$):** each 1-turn shield follows either an empty placement or a capture and expires on the next turn.
- **Cross-Heal repaired cracks ($\le 4n\lfloor n^2/4\rfloor$):** each Cross-Heal repair charges to an unordered opposite-owner pair `{captured square, healed square}` sharing a row or column; once captured, the square locks permanently so that pair can never heal again. Each of the $2n$ lines has at most $\lfloor n^2/4\rfloor$ opposite-owner pairs, and each heal repairs at most 2 cracks.

## License

MIT License — see [LICENSE](LICENSE).
