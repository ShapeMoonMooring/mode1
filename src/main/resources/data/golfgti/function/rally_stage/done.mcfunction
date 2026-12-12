tellraw @a {"text":"Pine Ridge Rally Stage is built: 1041 blocks of lap. You are beside the start arch. Stop on the start line: you are counted down, and timed to the flying finish.","color":"gold"}
kill @e[type=minecraft:marker,tag=golfgti_rally,distance=..287]
summon minecraft:marker ~34 ~1 ~138 {Tags:["golfgti_rally","golfgti_stage","gs:pine_ridge"]}
summon minecraft:marker ~-26 ~1 ~138 {Tags:["golfgti_rally","golfgti_note","gn:0:right_4"]}
summon minecraft:marker ~-53 ~1 ~125 {Tags:["golfgti_rally","golfgti_note","gn:1:water"]}
summon minecraft:marker ~-72 ~1 ~99 {Tags:["golfgti_rally","golfgti_note","gn:2:left_3"]}
summon minecraft:marker ~-114 ~1 ~86 {Tags:["golfgti_rally","golfgti_note","gn:3:right_2"]}
summon minecraft:marker ~-135 ~2 ~-125 {Tags:["golfgti_rally","golfgti_note","gn:4:hairpin_right"]}
summon minecraft:marker ~-109 ~5 ~-83 {Tags:["golfgti_rally","golfgti_note","gn:5:hairpin_left"]}
summon minecraft:marker ~-89 ~8 ~-128 {Tags:["golfgti_rally","golfgti_note","gn:6:hairpin_right"]}
summon minecraft:marker ~-63 ~10 ~-86 {Tags:["golfgti_rally","golfgti_note","gn:7:left_1"]}
summon minecraft:marker ~-32 ~10 ~-74 {Tags:["golfgti_rally","golfgti_note","gn:8:jump"]}
summon minecraft:marker ~27 ~8 ~-74 {Tags:["golfgti_rally","golfgti_note","gn:9:right_5"]}
summon minecraft:marker ~63 ~6 ~-49 {Tags:["golfgti_rally","golfgti_note","gn:10:left_3"]}
summon minecraft:marker ~86 ~5 ~-29 {Tags:["golfgti_rally","golfgti_note","gn:11:right_3"]}
summon minecraft:marker ~132 ~2 ~80 {Tags:["golfgti_rally","golfgti_note","gn:12:right_3"]}
summon minecraft:marker ~108 ~1 ~129 {Tags:["golfgti_rally","golfgti_note","gn:13:right_3"]}
summon minecraft:marker ~102 ~1 ~135 {Tags:["golfgti_rally","golfgti_note","gn:14:finish"]}
forceload remove ~-192 ~-192 ~-97 ~-97
forceload remove ~-192 ~-96 ~-97 ~-1
forceload remove ~-192 ~ ~-97 ~95
forceload remove ~-192 ~96 ~-97 ~191
forceload remove ~-96 ~-192 ~-1 ~-97
forceload remove ~-96 ~-96 ~-1 ~-1
forceload remove ~-96 ~ ~-1 ~95
forceload remove ~-96 ~96 ~-1 ~191
forceload remove ~ ~-192 ~95 ~-97
forceload remove ~ ~-96 ~95 ~-1
forceload remove ~ ~ ~95 ~95
forceload remove ~ ~96 ~95 ~191
forceload remove ~96 ~-192 ~191 ~-97
forceload remove ~96 ~-96 ~191 ~-1
forceload remove ~96 ~ ~191 ~95
forceload remove ~96 ~96 ~191 ~191
tp @a[distance=..48] ~48 ~ ~129 90 0
kill @s
