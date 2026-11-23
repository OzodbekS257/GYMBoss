-- Схема базы данных BOSSGYM.
-- Файл повторяет структуру, которую Room создаёт из аннотаций, и служит
-- документацией: его можно выполнить в любом клиенте SQLite и посмотреть связи.

PRAGMA foreign_keys = ON;

-- 1. Справочник групп мышц.
CREATE TABLE muscle_groups (
    id        INTEGER PRIMARY KEY AUTOINCREMENT,
    name      TEXT NOT NULL,
    color_hex TEXT NOT NULL
);
CREATE UNIQUE INDEX index_muscle_groups_name ON muscle_groups (name);

-- 2. Справочник упражнений. Связь «один-ко-многим» с группами мышц.
CREATE TABLE exercises (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    name            TEXT NOT NULL,
    muscle_group_id INTEGER NOT NULL,
    is_bodyweight   INTEGER NOT NULL DEFAULT 0,
    default_sets    INTEGER NOT NULL DEFAULT 3,
    default_reps    INTEGER NOT NULL DEFAULT 10,
    is_custom       INTEGER NOT NULL DEFAULT 0,
    FOREIGN KEY (muscle_group_id) REFERENCES muscle_groups (id) ON DELETE CASCADE
);
CREATE INDEX index_exercises_muscle_group_id ON exercises (muscle_group_id);
CREATE UNIQUE INDEX index_exercises_name ON exercises (name);

-- 3. Тренировки. Одна тренировка на день.
CREATE TABLE workouts (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    title       TEXT NOT NULL,
    date        INTEGER NOT NULL,
    is_finished INTEGER NOT NULL DEFAULT 0,
    started_at  INTEGER,
    finished_at INTEGER
);
CREATE UNIQUE INDEX index_workouts_date ON workouts (date);

-- 4. Связующая таблица: связь «многие-ко-многим» тренировок и упражнений.
CREATE TABLE workout_exercises (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    workout_id   INTEGER NOT NULL,
    exercise_id  INTEGER NOT NULL,
    position     INTEGER NOT NULL,
    rest_seconds INTEGER NOT NULL DEFAULT 90,
    note         TEXT,
    FOREIGN KEY (workout_id) REFERENCES workouts (id) ON DELETE CASCADE,
    FOREIGN KEY (exercise_id) REFERENCES exercises (id) ON DELETE CASCADE
);
CREATE INDEX index_workout_exercises_workout_id ON workout_exercises (workout_id);
CREATE INDEX index_workout_exercises_exercise_id ON workout_exercises (exercise_id);
CREATE UNIQUE INDEX index_workout_exercises_workout_id_exercise_id
    ON workout_exercises (workout_id, exercise_id);

-- 5. Подходы. Связь «один-ко-многим» со строкой связующей таблицы.
CREATE TABLE exercise_sets (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    workout_exercise_id INTEGER NOT NULL,
    set_number          INTEGER NOT NULL,
    weight              REAL NOT NULL,
    reps                INTEGER NOT NULL,
    is_done             INTEGER NOT NULL DEFAULT 0,
    FOREIGN KEY (workout_exercise_id) REFERENCES workout_exercises (id) ON DELETE CASCADE
);
CREATE INDEX index_exercise_sets_workout_exercise_id ON exercise_sets (workout_exercise_id);
CREATE UNIQUE INDEX index_exercise_sets_workout_exercise_id_set_number
    ON exercise_sets (workout_exercise_id, set_number);
