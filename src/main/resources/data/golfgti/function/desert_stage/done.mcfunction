tellraw @a {"text":"Dune Sea Rally Stage is built: 1066 blocks of lap. You are beside the start arch. Stop on the start line: you are counted down, and timed to the flying finish.","color":"gold"}
kill @e[type=minecraft:marker,tag=golfgti_rally,distance=..295]
summon minecraft:marker ~70 ~1 ~88 {Tags:["golfgti_rally","golfgti_stage","gs:dune_sea"]}
summon minecraft:marker ~ ~1 ~88 {Tags:["golfgti_rally","golfgti_note","gn:0:right_6"]}
summon minecraft:marker ~-69 ~3 ~49 {Tags:["golfgti_rally","golfgti_note","gn:1:left_5"]}
summon minecraft:marker ~-111 ~4 ~41 {Tags:["golfgti_rally","golfgti_note","gn:2:jump"]}
summon minecraft:marker ~-161 ~2 ~50 {Tags:["golfgti_rally","golfgti_note","gn:3:right_4"]}
summon minecraft:marker ~-197 ~4 ~-75 {Tags:["golfgti_rally","golfgti_note","gn:4:hairpin_right"]}
summon minecraft:marker ~-164 ~5 ~-29 {Tags:["golfgti_rally","golfgti_note","gn:5:left_3"]}
summon minecraft:marker ~-31 ~5 ~-26 {Tags:["golfgti_rally","golfgti_note","gn:6:jump"]}
summon minecraft:marker ~136 ~4 ~-55 {Tags:["golfgti_rally","golfgti_note","gn:7:right_6"]}
summon minecraft:marker ~159 ~1 ~71 {Tags:["golfgti_rally","golfgti_note","gn:8:right_4"]}
summon minecraft:marker ~138 ~1 ~87 {Tags:["golfgti_rally","golfgti_note","gn:9:finish"]}
forceload remove ~-240 ~-144 ~-145 ~-49
forceload remove ~-240 ~-48 ~-145 ~47
forceload remove ~-240 ~48 ~-145 ~143
forceload remove ~-144 ~-144 ~-49 ~-49
forceload remove ~-144 ~-48 ~-49 ~47
forceload remove ~-144 ~48 ~-49 ~143
forceload remove ~-48 ~-144 ~47 ~-49
forceload remove ~-48 ~-48 ~47 ~47
forceload remove ~-48 ~48 ~47 ~143
forceload remove ~48 ~-144 ~143 ~-49
forceload remove ~48 ~-48 ~143 ~47
forceload remove ~48 ~48 ~143 ~143
forceload remove ~144 ~-144 ~239 ~-49
forceload remove ~144 ~-48 ~239 ~47
forceload remove ~144 ~48 ~239 ~143
tp @a[distance=..48] ~84 ~ ~79 90 0
kill @s
