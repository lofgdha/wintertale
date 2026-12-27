execute if entity @e[type=wintertale:snowman_king] run say PASS snowman king
execute unless entity @e[type=wintertale:snowman_king] run say FAIL snowman king
execute if entity @e[type=wintertale:snowman_big] run say PASS snowman big
execute unless entity @e[type=wintertale:snowman_big] run say FAIL snowman big
execute if entity @e[type=wintertale:snowman_quick] run say PASS snowman quick
execute unless entity @e[type=wintertale:snowman_quick] run say FAIL snowman quick
execute if entity @e[type=wintertale:snowman_plain] run say PASS snowman plain
execute unless entity @e[type=wintertale:snowman_plain] run say FAIL snowman plain
execute if block 10 205 12 wintertale:big_tree[part=4,lights=2] run say PASS big tree stands
execute unless block 10 205 12 wintertale:big_tree[part=4,lights=2] run say FAIL big tree stands
execute if block 0 203 1 wintertale:garland_color[shape=14] run say PASS garland 0
execute unless block 0 203 1 wintertale:garland_color[shape=14] run say FAIL garland 0
execute if block 1 203 1 wintertale:garland_color[shape=13] run say PASS garland 1
execute unless block 1 203 1 wintertale:garland_color[shape=13] run say FAIL garland 1
execute if block 2 203 1 wintertale:garland_color[shape=12] run say PASS garland 2
execute unless block 2 203 1 wintertale:garland_color[shape=12] run say FAIL garland 2
execute if block 3 203 1 wintertale:garland_color[shape=11] run say PASS garland 3
execute unless block 3 203 1 wintertale:garland_color[shape=11] run say FAIL garland 3
execute if block 4 203 1 wintertale:garland_color[shape=10] run say PASS garland 4
execute unless block 4 203 1 wintertale:garland_color[shape=10] run say FAIL garland 4
execute if block 5 203 1 wintertale:garland_color[shape=14] run say PASS garland 5
execute unless block 5 203 1 wintertale:garland_color[shape=14] run say FAIL garland 5
execute if block 6 203 1 wintertale:garland_color[shape=13] run say PASS garland 6
execute unless block 6 203 1 wintertale:garland_color[shape=13] run say FAIL garland 6
execute if block 7 203 1 wintertale:garland_color[shape=12] run say PASS garland 7
execute unless block 7 203 1 wintertale:garland_color[shape=12] run say FAIL garland 7
execute if block 8 203 1 wintertale:garland_color[shape=11] run say PASS garland 8
execute unless block 8 203 1 wintertale:garland_color[shape=11] run say FAIL garland 8
execute if block 9 203 1 wintertale:garland_color[shape=10] run say PASS garland 9
execute unless block 9 203 1 wintertale:garland_color[shape=10] run say FAIL garland 9
execute if block 0 205 1 wintertale:garland_warm[shape=5] run say PASS short garland 0
execute unless block 0 205 1 wintertale:garland_warm[shape=5] run say FAIL short garland 0
execute if block 1 205 1 wintertale:garland_warm[shape=4] run say PASS short garland 1
execute unless block 1 205 1 wintertale:garland_warm[shape=4] run say FAIL short garland 1
execute if block 2 205 1 wintertale:garland_warm[shape=3] run say PASS short garland 2
execute unless block 2 205 1 wintertale:garland_warm[shape=3] run say FAIL short garland 2
execute if block 12 203 1 wintertale:wreath run say PASS wreath
execute unless block 12 203 1 wintertale:wreath run say FAIL wreath
execute if block 0 201 9 wintertale:gift_red{note:"hi",content:{id:"minecraft:diamond",count:3}} run say PASS gift data
execute unless block 0 201 9 wintertale:gift_red{note:"hi",content:{id:"minecraft:diamond",count:3}} run say FAIL gift data
setblock 4 203 0 minecraft:air destroy
setblock 0 201 9 minecraft:air destroy
setblock 16 201 9 minecraft:air destroy
setblock 10 203 12 minecraft:air destroy
schedule function smoke:after 10t
