tp @a 34.5 101 26.5 -90 5
gamemode survival @a
summon wintertale:sled 34.5 101 26.5 {Rotation:[-90f,0f],Tags:["test"]}
ride @p mount @e[type=wintertale:sled,tag=test,limit=1]
schedule function scene:p10 60t
