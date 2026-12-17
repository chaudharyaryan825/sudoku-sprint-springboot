# Sudoku Sprint (Spring Boot)

A timed Sudoku game with three difficulty levels, a MySQL leaderboard and a visualiser that shows the backtracking solver step by step.

All Sudoku logic (puzzle generator, unique-solution check, solver, answer checking) is written in **Java** and served through a **Spring Boot REST API**. React is used only for the user interface; it sends every request to the Spring Boot backend.

> An earlier MERN version of this project lives at [sudoku-sprint](https://github.com/chaudharyaryan825/sudoku-sprint).

## Features
- Easy, medium and hard levels (45, 35 and 27 given cells)
- Every puzzle has exactly one solution
- Timer starts at the first digit entered
- Check: marks all wrong cells in red, limited to 3 uses per game
- Submit: rejects an incomplete or wrong board without showing the mistake
- Leaderboard: 10 fastest times for each level, stored in MySQL
- Watch solver: animated backtracking (green = placement, red = backtrack) with a speed slider

## Stack
Java 17, Spring Boot 3 (Web, Data JPA, Validation), MySQL, React (Vite)

## How it works
```
React (port 5173)  --HTTP/JSON-->  Spring Boot (port 8081)  -->  SudokuEngine.java
                                         |
                                         +-->  Spring Data JPA  -->  MySQL (sudoku_db.scores)
```

- `SudokuEngine` builds a random full grid with a backtracking solver, then removes cells one at a time and keeps a removal only if the puzzle still has exactly one solution.
- The solver picks the empty cell with the fewest possible values first, which keeps generation fast.
- The visualiser uses a plain row-by-row backtracking solver that records each placement and backtrack, so the browser can animate them.

## Run
Requirements: JDK 17+, Maven, MySQL 8, Node.js 18+.

1. Start MySQL. The database `sudoku_db` and the `scores` table are created automatically.
2. Backend:
   ```
   cd backend
   set DB_PASSWORD=your_mysql_password        (Windows CMD)
   export DB_PASSWORD=your_mysql_password     (macOS / Linux)
   mvn spring-boot:run                        (runs on http://localhost:8081)
   ```
   `DB_USER` defaults to `root` and `DB_URL` to `jdbc:mysql://localhost:3306/sudoku_db`.
3. Frontend (new terminal):
   ```
   cd client
   npm install
   npm run dev                                (opens on http://localhost:5173)
   ```
4. Tests: `cd backend && mvn test` (uses an in-memory H2 database, no MySQL needed).

## API
| Method | Endpoint | Body / query | Returns |
|---|---|---|---|
| GET | `/api/generate` | `?difficulty=easy\|medium\|hard` | `{puzzle, solution}` |
| POST | `/api/verify` | `{puzzle, board}` | `{correct, wrongCells, empty}` |
| POST | `/api/solve` | `{puzzle}` | `{steps, placements, backtracks, solution, capped}` |
| POST | `/api/scores` | `{playerName, timeSeconds, difficulty}` | saved score |
| GET | `/api/scores` | `?difficulty=` | 10 fastest times |

## Project structure
```
backend/src/main/java/com/aryan/sudokusprint/
  engine/SudokuEngine.java        all Sudoku logic (pure Java)
  controller/SudokuController.java   /api/generate, /api/verify, /api/solve
  controller/ScoreController.java    /api/scores
  model/Score.java                JPA entity -> scores table
  repository/ScoreRepository.java    Spring Data JPA queries
  dto/Requests.java               request bodies + validation
  config/WebConfig.java           CORS for the React dev server
  config/ErrorHandler.java        {"error": "..."} responses
client/src/App.jsx                React UI
```

## Author
Aryan Chaudhary, MCA, KIET Group of Institutions
