setblock 6 101 3 minecraft:air
setblock 7 101 3 minecraft:air
fill 2 101 6 5 101 8 minecraft:air replace #scene:gifts
time set 18000
gamemode spectator @a
tp @a 6.5 102.6 12.2 172 8
execute as @p at @s run dedmoroz
schedule function scene:p5 60t
