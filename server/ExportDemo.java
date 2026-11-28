public class ExportDemo {
 public static void main(String[] args) {
  Main.Game game = new Main.Game(7);
  while (game.end.isEmpty() && game.tick<360) game.advance();
  System.out.print("["+String.join(",",game.frames)+"]");
 }
}
