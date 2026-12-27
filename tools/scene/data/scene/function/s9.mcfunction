time set 5000
gamemode spectator @a
clear @a
tp @a 11.5 102.6 31.5 180 18
summon wintertale:sled 11.5 101 27.5 {Rotation:[35f,0f],Passengers:[{id:"minecraft:villager",NoAI:1b},{id:"minecraft:villager",NoAI:1b}]}
setblock 14 104 28 minecraft:spruce_planks
setblock 14 103 28 wintertale:mistletoe
schedule function scene:p9 60t
