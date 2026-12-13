# Runs once (re-run it with /scoreboard players set #setup look 0). Edit the summons for your scene.
scoreboard players set #setup look 1
forceload add -16 -16 24 16
fill -16 99 -16 24 99 12 minecraft:grass_block
fill -16 100 -16 24 110 12 minecraft:air
kill @e[type=!player]
time set noon
gamerule doDaylightCycle false
gamerule doWeatherCycle false
gamerule doMobSpawning false
weather clear
# NoAI keeps subjects still and facing the camera; Rotation [0f,0f] faces south (+z), toward camera 0.
summon tdcore:unit -2 100 0 {NoAI:1b,Rotation:[0f,0f],TdUnit:{DataVersion:2,Class:"tdcore:militia",Level:1},HandItems:[{id:"minecraft:iron_sword",count:1},{}]}
# Wave mobs with a role: run the command at a position and rotation, then freeze and fireproof them.
execute positioned 2 100 0 rotated 0 0 run td spawnrole tdcore:brute 25
execute as @e[type=!player,type=!tdcore:unit] run data merge entity @s {NoAI:1b}
effect give @e[type=!player] minecraft:fire_resistance infinite 0 true
