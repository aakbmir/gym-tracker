-- One-time copy of your data from the old tables into the renamed ones:
--   exercise -> exercises_master, set_entry -> exercise_sets, diet_item -> diet_items
-- Run it once on the database AFTER the new version of the app has started once (it creates the new tables).
-- Ids are kept, so workout_plan and diet_log keep pointing at the right rows.

begin;

-- 1. The new tables were filled with the starter library / diet plan on first start: remove those rows.
delete from gym.exercise_sets;
delete from gym.exercises_master;
delete from gym.diet_items;

-- 2. Copy, keeping the ids (parents before children).
insert into gym.exercises_master (id, body_part, name, equipment, target_sets, target_reps, notes, position)
select id, body_part, name, equipment, target_sets, target_reps, notes, position from gym.exercise;

insert into gym.exercise_sets (id, exercise_id, workout_date, set_number, reps, weight, notes)
select id, exercise_id, workout_date, set_number, reps, weight, notes from gym.set_entry;

insert into gym.diet_items (id, meal, food, quantity, calories, protein, carbs, fat, position)
select id, meal, food, quantity, calories, protein, carbs, fat, position from gym.diet_item;

-- 3. New rows get ids after the copied ones.
select setval(pg_get_serial_sequence('gym.exercises_master', 'id'), coalesce((select max(id) from gym.exercises_master), 0) + 1, false);
select setval(pg_get_serial_sequence('gym.exercise_sets', 'id'), coalesce((select max(id) from gym.exercise_sets), 0) + 1, false);
select setval(pg_get_serial_sequence('gym.diet_items', 'id'), coalesce((select max(id) from gym.diet_items), 0) + 1, false);

-- 4. Drop the old tables. "cascade" also removes the old links from workout_plan and diet_log to them;
--    the next app start links those tables to the new ones.
drop table gym.set_entry;
drop table gym.exercise cascade;
drop table gym.diet_item cascade;
drop table if exists gym.flyway_schema_history;

commit;
