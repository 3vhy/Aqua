#!/bin/bash
# Renders 3D models to a contact sheet without the game: tools/modelview/run.sh out.png scene [cell] [columns]
# Scenes are listed in Scenes.java. Extra JVM options go in VIEW_OPTS (for example "-Dglint=1 -Dtime=3").
set -e
cd "$(dirname "$0")/../.."
OUT=build/modelview; mkdir -p $OUT
G=~/.gradle/caches
CP=$(find $G/modules-2 -name 'joml-1*.jar' -o -name 'lwjgl-3*.jar' -o -name 'lwjgl-glfw-3*.jar' -o -name 'lwjgl-opengl-3*.jar' | grep -v sources | tr '\n' ':')
MC=$(ls .gradle/loom-cache/minecraftMaven/net/minecraft/*/*/*.jar | grep -v sources | tr '\n' ':')
# Compiled classes of the client are the fallback for what is not listed below.
LIBS=build/classes/java/main:$(find $G/modules-2 -name 'fabric-loader-0*.jar' -o -name 'jspecify*.jar' -o -name 'annotations-2*.jar' -o -name 'slf4j-api*.jar' | grep -v sources | tr '\n' ':')
S=src/main/java/dev/aqua/client
rm -rf $OUT/c; mkdir -p $OUT/c
unset JAVA_TOOL_OPTIONS
javac -nowarn -proc:none -d $OUT/c -cp "$CP$MC$LIBS" $S/cosmetic/{Mesh,BakedMesh,Material,Grain,MeshPacker,Occlusion}.java $S/render/Colors.java \
  $(ls $S/cosmetic/model/*.java) $S/cosmetic/knife/KnifeMotion.java $S/cosmetic/character/{Rig,RigPose,Figures,Creatures,Folk,Characters}.java tools/modelview/*.java 2>&1 | grep -v '^Note' || true
xvfb-run -a -s "-screen 0 320x240x24" java -Xmx1500m $VIEW_OPTS -Dcell=${3:-420} -Dcols=${4:-4} -Dshaders=src/main/resources/assets/aqua/shaders/core \
  -cp "$OUT/c:$CP$MC$LIBS" dev.aqua.client.cosmetic.ModelViewer "$1" "$2"
