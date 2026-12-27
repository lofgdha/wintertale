execute if block 18 200 3 minecraft:stone if block 18 201 3 minecraft:air run say PASS snow melted after a restart
execute if block 18 201 3 wintertale:fight_snow run say FAIL snow melted after a restart
execute if entity @a[x=34.5,y=101,z=26.5,distance=..5] run say SLED STUCK
execute if entity @a[x=38,y=95,z=15,dx=200,dy=20,dz=30] run say SLED PASSED 38
execute if entity @a[x=43,y=95,z=15,dx=200,dy=20,dz=30] run say SLED PASSED 43
execute if entity @a[x=46,y=95,z=15,dx=200,dy=20,dz=30] run say SLED PASSED 46
execute if entity @a[x=52,y=95,z=15,dx=200,dy=20,dz=30] run say SLED PASSED 52
execute if entity @a[x=61,y=95,z=15,dx=200,dy=20,dz=30] run say SLED PASSED 61
execute if entity @a[x=70,y=95,z=15,dx=200,dy=20,dz=30] run say SLED PASSED 70
execute if entity @a[x=80,y=95,z=15,dx=200,dy=20,dz=30] run say SLED PASSED 80
say SHOTS DONE
