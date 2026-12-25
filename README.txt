PlateformeJeux - 10 jeux, console + site web (Java pur)

Compiler (a la racine du projet) :
  javac -d out src/*.java src/core/*.java src/games/*.java src/web/*.java

Version console :   java -cp out Main
Version site web :  java -cp out web.WebServer   puis http://localhost:8080
