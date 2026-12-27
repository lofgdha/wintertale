execute if block 10 201 12 minecraft:air run say PASS whole tree falls
execute unless block 10 201 12 minecraft:air run say FAIL whole tree falls
execute if block 10 205 12 minecraft:air run say PASS tree top falls
execute unless block 10 205 12 minecraft:air run say FAIL tree top falls
execute if entity @e[type=item,nbt={Item:{id:"wintertale:big_tree",count:1}}] run say PASS tree drops itself
execute unless entity @e[type=item,nbt={Item:{id:"wintertale:big_tree",count:1}}] run say FAIL tree drops itself
execute if block 4 203 1 minecraft:air run say PASS garland drops without support
execute unless block 4 203 1 minecraft:air run say FAIL garland drops without support
execute if block 0 203 1 wintertale:garland_color[shape=9] run say PASS split left 0
execute unless block 0 203 1 wintertale:garland_color[shape=9] run say FAIL split left 0
execute if block 1 203 1 wintertale:garland_color[shape=8] run say PASS split left 1
execute unless block 1 203 1 wintertale:garland_color[shape=8] run say FAIL split left 1
execute if block 2 203 1 wintertale:garland_color[shape=7] run say PASS split left 2
execute unless block 2 203 1 wintertale:garland_color[shape=7] run say FAIL split left 2
execute if block 3 203 1 wintertale:garland_color[shape=6] run say PASS split left 3
execute unless block 3 203 1 wintertale:garland_color[shape=6] run say FAIL split left 3
execute if block 5 203 1 wintertale:garland_color[shape=14] run say PASS split right 0
execute unless block 5 203 1 wintertale:garland_color[shape=14] run say FAIL split right 0
execute if block 6 203 1 wintertale:garland_color[shape=13] run say PASS split right 1
execute unless block 6 203 1 wintertale:garland_color[shape=13] run say FAIL split right 1
execute if block 7 203 1 wintertale:garland_color[shape=12] run say PASS split right 2
execute unless block 7 203 1 wintertale:garland_color[shape=12] run say FAIL split right 2
execute if block 8 203 1 wintertale:garland_color[shape=11] run say PASS split right 3
execute unless block 8 203 1 wintertale:garland_color[shape=11] run say FAIL split right 3
execute if block 9 203 1 wintertale:garland_color[shape=10] run say PASS split right 4
execute unless block 9 203 1 wintertale:garland_color[shape=10] run say FAIL split right 4
execute if entity @e[type=item,nbt={Item:{id:"minecraft:diamond"}}] run say PASS broken gift gives its content
execute unless entity @e[type=item,nbt={Item:{id:"minecraft:diamond"}}] run say FAIL broken gift gives its content
execute if entity @e[type=item,nbt={Item:{id:"wintertale:ice_crown",components:{"minecraft:lore":["Petya"]}}}] run say PASS crown keeps the names
execute unless entity @e[type=item,nbt={Item:{id:"wintertale:ice_crown",components:{"minecraft:lore":["Petya"]}}}] run say FAIL crown keeps the names
schedule function smoke:melt 260t
