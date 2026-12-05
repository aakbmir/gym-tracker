-- Diet Today ticks single foods of a plan meal ("3 eggs", "oats 50 g"), and the amount can be changed for the day.
-- component: position of the food within the plan item (null = the whole item, as logged before this change).
alter table diet_log add column component integer;
alter table diet_log add column quantity varchar(300) not null default '';
