# Runs every tick. Builds the scene once, then holds the camera where #cam says.
scoreboard objectives add look dummy
execute unless score #setup look matches 1 run function look:setup
execute unless score #cam look matches 0.. run scoreboard players set #cam look 0
# Creative, not spectator: hover names and crosshair targets only show outside spectator.
gamemode creative @a
# Empty hands, so nothing (like the Ars Nouveau starter book) covers the view.
clear @a
# Camera presets: tp @a <x> <y> <z> <yaw> <pitch>. Yaw 0 looks south (+z), 90 west, 180 north, 270 east.
# Switch with the chat command: /scoreboard players set #cam look <n>
execute if score #cam look matches 0 run tp @a 0 101.8 6 180 10
execute if score #cam look matches 1 run tp @a 2 100.6 2.9 180 22
