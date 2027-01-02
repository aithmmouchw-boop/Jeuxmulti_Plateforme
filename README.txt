PlateformeJeux - 16 jeux

Compiler (a la racine du projet) :
  javac -d out src/Main.java src/core/*.java src/games/*.java src/web/*.java src/db/*.java src/net/*.java

SITE WEB + WEBSOCKET + BASE DE DONNEES (version recommandee) :
  Windows :    java -cp "out;lib/h2.jar" net.WebSocketServer
  Mac/Linux :  java -cp "out:lib/h2.jar" net.WebSocketServer
  puis ouvrir http://localhost:8080   (variable PORT pour changer le port)

Autres modes :
  Console, un PC :                 java -cp out Main
  Sockets TCP + client console :   java -cp "out;lib/h2.jar" net.RoomServer   puis   java -cp out net.GameClient localhost
  Ancien site (HTTP, sans BD) :    java -cp out web.WebServer
