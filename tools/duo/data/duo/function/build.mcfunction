fill -40 99 -40 40 99 40 minecraft:stone
fill -40 100 -40 40 100 40 minecraft:grass_block
fill -40 100 8 40 100 40 minecraft:sand
fill -16 101 -14 -12 104 -10 minecraft:spruce_planks hollow
fill -14 101 -10 -14 102 -10 minecraft:air
fill 12 100 -14 15 100 -11 minecraft:farmland[moisture=7]
fill 12 101 -14 15 101 -11 minecraft:wheat[age=5]
fill 14 101 0 15 101 1 minecraft:snow[layers=3]
fill 9 101 4 9 104 4 minecraft:spruce_log
fill -8 101 -6 -8 104 -6 minecraft:spruce_log
fill -14 101 9 -11 102 9 minecraft:snow_block
setblock 0 101 0 wintertale:snow_fight
time set 6000
weather clear 1000000
clear @a
effect give @a minecraft:saturation infinite 0 true
