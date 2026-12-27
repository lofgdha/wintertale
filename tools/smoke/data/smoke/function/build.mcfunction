fill 0 200 0 20 206 0 minecraft:stone
fill 0 200 1 20 206 1 minecraft:air
setblock 0 203 1 wintertale:garland_color[facing=south]
setblock 1 203 1 wintertale:garland_color[facing=south]
setblock 2 203 1 wintertale:garland_color[facing=south]
setblock 3 203 1 wintertale:garland_color[facing=south]
setblock 4 203 1 wintertale:garland_color[facing=south]
setblock 5 203 1 wintertale:garland_color[facing=south]
setblock 6 203 1 wintertale:garland_color[facing=south]
setblock 7 203 1 wintertale:garland_color[facing=south]
setblock 8 203 1 wintertale:garland_color[facing=south]
setblock 9 203 1 wintertale:garland_color[facing=south]
setblock 0 205 1 wintertale:garland_warm[facing=south]
setblock 1 205 1 wintertale:garland_warm[facing=south]
setblock 2 205 1 wintertale:garland_warm[facing=south]
fill 0 200 4 20 200 6 minecraft:stone
setblock 0 201 5 wintertale:ornament_red
setblock 1 201 5 wintertale:ornament_gold
setblock 2 201 5 wintertale:ornament_blue
setblock 3 201 5 wintertale:ornament_green
setblock 4 201 5 wintertale:ornament_silver
setblock 5 201 5 wintertale:ornament_purple
setblock 6 201 5 wintertale:tree_star
setblock 7 201 5 wintertale:snow_globe
setblock 8 201 5 wintertale:candy_cane
setblock 9 201 5 wintertale:mini_tree
setblock 10 201 5 wintertale:mandarins
setblock 11 201 5 wintertale:gift_red
setblock 12 201 5 wintertale:gift_green
setblock 13 201 5 wintertale:gift_blue
setblock 14 201 5 wintertale:gift_gold
setblock 12 203 1 wintertale:wreath[facing=south]
setblock 14 203 1 wintertale:stocking[facing=south]
setblock 0 201 9 wintertale:gift_red{content:{id:"minecraft:diamond",count:3},giver_name:"Test",note:"hi"}
setblock 10 200 12 minecraft:stone
setblock 10 201 12 wintertale:big_tree[part=0,lights=2,balls=3]
setblock 10 202 12 wintertale:big_tree[part=1,lights=2,balls=3]
setblock 10 203 12 wintertale:big_tree[part=2,lights=2,balls=3]
setblock 10 204 12 wintertale:big_tree[part=3,lights=2,balls=3]
setblock 10 205 12 wintertale:big_tree[part=4,lights=2,balls=3]
setblock 16 201 9 wintertale:ice_crown{components:{"minecraft:lore":["Petya"]}}
summon wintertale:snowman_plain 20 201 20
summon wintertale:snowman_quick 22 201 20
summon wintertale:snowman_big 24 201 20
summon wintertale:snowman_king 27 201 20
setblock 18 200 3 minecraft:stone
setblock 18 201 3 wintertale:fight_snow
setblock 20 200 3 minecraft:stone
setblock 20 201 3 minecraft:snow
execute unless block 18 201 3 wintertale:fight_snow run say FAIL battle snow placed
schedule function smoke:check 20t
