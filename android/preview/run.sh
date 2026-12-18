#!/bin/sh
# Draws previews and tests every size for cut text. Usage: preview/run.sh <output folder>
cd "$(dirname "$0")/.." && D=/usr/share/fonts/truetype/roboto/unhinted/RobotoTTF
javac -d "$1" src/com/sajipandalam/worldtimeboard/Sky.java src/com/sajipandalam/worldtimeboard/City.java src/com/sajipandalam/worldtimeboard/Board.java preview/Preview.java &&
java -Djava.awt.headless=true -cp "$1" com.sajipandalam.worldtimeboard.Preview $D/Roboto-Regular.ttf $D/Roboto-Bold.ttf "$1"
