execute if block 18 201 3 minecraft:air run say PASS battle snow melts
execute unless block 18 201 3 minecraft:air run say FAIL battle snow melts
execute if block 20 201 3 minecraft:snow run say PASS real snow stays
execute unless block 20 201 3 minecraft:snow run say FAIL real snow stays
setblock 18 201 3 wintertale:fight_snow
say SMOKE DONE
stop
