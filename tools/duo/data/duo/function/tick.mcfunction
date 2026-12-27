execute as @a[tag=pve] at @s anchored eyes positioned as @e[type=#duo:snowmen,sort=nearest,limit=1] run rotate @s facing ~ ~1.7 ~
execute as @a[tag=pvp] at @s anchored eyes positioned as @a[tag=pvp,distance=0.5..,limit=1] run rotate @s facing ~ ~1.8 ~
execute at @e[type=wintertale:snowdrift,limit=1] run tp @a[tag=pve,distance=2..,limit=1] ~1.3 ~ ~
execute as @a[tag=pve,x=0,y=101,z=0,distance=18..] run tp @s 3 101 3
execute as @a[tag=pve] if items entity @s container.* #duo:treats run function duo:treat
