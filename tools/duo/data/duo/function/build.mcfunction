fill -40 99 -40 40 99 40 minecraft:stone
fill -40 100 -40 40 100 40 minecraft:snow_block
fill 9 101 4 9 104 4 minecraft:spruce_log
fill -8 101 -6 -8 104 -6 minecraft:spruce_log
fill -14 101 9 -11 102 9 minecraft:snow_block
setblock 0 101 0 wintertale:snow_fight
time set 6000
weather clear 1000000
clear @a
effect give @a minecraft:saturation infinite 0 true
