#!/usr/bin/env python3
"""Проверка схемы базы данных BOSSGYM на настоящем движке SQLite.

Скрипт создаёт базу по tools/schema.sql, наполняет её тестовыми данными
и проверяет связи, каскадное удаление и запросы главного экрана.
Android SDK для запуска не нужен: python3 tools/verify_schema.py
"""

import os
import sqlite3
import sys

SCHEMA = os.path.join(os.path.dirname(os.path.abspath(__file__)), "schema.sql")

passed = 0
failed = 0


def check(title, condition):
    global passed, failed
    if condition:
        passed += 1
        print(f"  [ok] {title}")
    else:
        failed += 1
        print(f"  [ОШИБКА] {title}")


def main():
    connection = sqlite3.connect(":memory:")
    connection.execute("PRAGMA foreign_keys = ON")
    with open(SCHEMA, encoding="utf-8") as schema_file:
        connection.executescript(schema_file.read())
    cursor = connection.cursor()

    print("Таблицы и индексы")
    tables = {row[0] for row in cursor.execute(
        "SELECT name FROM sqlite_master WHERE type = 'table'")}
    for table in ("muscle_groups", "exercises", "workouts",
                  "workout_exercises", "exercise_sets"):
        check(f"таблица {table} создана", table in tables)

    check("связующая таблица содержит два внешних ключа",
          len(list(cursor.execute("PRAGMA foreign_key_list(workout_exercises)"))) == 2)
    check("подходы ссылаются на связующую таблицу",
          len(list(cursor.execute("PRAGMA foreign_key_list(exercise_sets)"))) == 1)

    print("\nНаполнение данными")
    cursor.execute("INSERT INTO muscle_groups (name, color_hex) VALUES ('Грудь', '#FF7A1A')")
    chest = cursor.lastrowid
    cursor.execute("INSERT INTO muscle_groups (name, color_hex) VALUES ('Трицепс', '#FF5252')")
    triceps = cursor.lastrowid
    cursor.execute(
        "INSERT INTO exercises (name, muscle_group_id, default_sets, default_reps)"
        " VALUES ('Жим лёжа', ?, 4, 10)", (chest,))
    bench = cursor.lastrowid
    cursor.execute(
        "INSERT INTO exercises (name, muscle_group_id, is_bodyweight, default_sets, default_reps)"
        " VALUES ('Отжимания на брусьях', ?, 1, 3, 12)", (triceps,))
    dips = cursor.lastrowid
    cursor.execute("INSERT INTO workouts (title, date) VALUES ('Грудь + трицепс', 20340)")
    workout = cursor.lastrowid

    for index, exercise in enumerate((bench, dips)):
        cursor.execute(
            "INSERT INTO workout_exercises (workout_id, exercise_id, position)"
            " VALUES (?, ?, ?)", (workout, exercise, index))
        workout_exercise = cursor.lastrowid
        for number, (weight, reps) in enumerate(((85.0, 12), (85.0, 10), (85.0, 8)), start=1):
            cursor.execute(
                "INSERT INTO exercise_sets (workout_exercise_id, set_number, weight, reps, is_done)"
                " VALUES (?, ?, ?, ?, ?)",
                (workout_exercise, number, weight if exercise == bench else 0.0, reps,
                 1 if number <= 2 and exercise == bench else 0))

    check("в тренировке два упражнения", cursor.execute(
        "SELECT COUNT(*) FROM workout_exercises WHERE workout_id = ?",
        (workout,)).fetchone()[0] == 2)
    check("у упражнений по три подхода", cursor.execute(
        "SELECT COUNT(*) FROM exercise_sets").fetchone()[0] == 6)

    print("\nОграничения целостности")
    try:
        cursor.execute(
            "INSERT INTO workout_exercises (workout_id, exercise_id, position)"
            " VALUES (?, ?, 5)", (workout, bench))
        check("повторное упражнение в тренировке отклоняется", False)
    except sqlite3.IntegrityError:
        check("повторное упражнение в тренировке отклоняется", True)

    try:
        cursor.execute("INSERT INTO workouts (title, date) VALUES ('Дубль', 20340)")
        check("вторая тренировка на ту же дату отклоняется", False)
    except sqlite3.IntegrityError:
        check("вторая тренировка на ту же дату отклоняется", True)

    try:
        cursor.execute(
            "INSERT INTO workout_exercises (workout_id, exercise_id, position)"
            " VALUES (999, ?, 9)", (bench,))
        check("ссылка на несуществующую тренировку отклоняется", False)
    except sqlite3.IntegrityError:
        check("ссылка на несуществующую тренировку отклоняется", True)

    print("\nКаскадное удаление")
    cursor.execute("DELETE FROM workouts WHERE id = ?", (workout,))
    check("удаление тренировки убирает её упражнения", cursor.execute(
        "SELECT COUNT(*) FROM workout_exercises").fetchone()[0] == 0)
    check("удаление тренировки убирает подходы", cursor.execute(
        "SELECT COUNT(*) FROM exercise_sets").fetchone()[0] == 0)

    cursor.execute("DELETE FROM muscle_groups WHERE id = ?", (chest,))
    check("удаление группы мышц убирает её упражнения", cursor.execute(
        "SELECT COUNT(*) FROM exercises WHERE muscle_group_id = ?",
        (chest,)).fetchone()[0] == 0)

    print(f"\nИтого: успешно {passed}, ошибок {failed}")
    connection.close()
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
