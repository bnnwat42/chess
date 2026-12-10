package client.exceptions;

import client.STATE;

public class HelpRenderer {
    public static void renderOptions(STATE userState) {
        System.out.println("Available commands: ");
        if (userState.equals(STATE.LOGGED_OUT)) {
            System.out.println("register <USERNAME> <PASSWORD> <EMAIL>");
            System.out.println("login <USERNAME> <PASSWORD>");
            System.out.println("quit");
            System.out.println("help");
        } else if (userState.equals(STATE.LOGGED_IN)) {
            System.out.println("create <NAME>");
            System.out.println("list");
            System.out.println("join <ID> [(W)HITE|(B)LACK]");
            System.out.println("observe <ID>");
            System.out.println("logout");
            System.out.println("quit");
            System.out.println("help");
        } else if (userState.equals(STATE.IN_GAME)) {
            System.out.println("help");
            System.out.println("redraw");
            System.out.println("leave");
            System.out.println("resign");
            System.out.println("highlight <pos>");
            System.out.println("move <startPos> <endPos>");
        } else if (userState.equals(STATE.OBSERVING)) {
            System.out.println("quit");
            System.out.println("help");
        } else if (userState.equals(STATE.OBSERVING)) {
            System.out.println("help");
            System.out.println("redraw");
            System.out.println("leave");
            System.out.println("highlight <pos>");
        }
    }

    public static void help(String[] response, STATE userState) {
        if (response.length == 1) {
            HelpRenderer.renderOptions(userState);
        } else if (userState.equals(STATE.LOGGED_OUT)) {
            switch (response[1]) {
                case "register" -> System.out.println("register <USERNAME> <PASSWORD> <EMAIL> - create an account");
                case "login" -> System.out.println("login <USERNAME> <PASSWORD> - login into an account");
                case "quit" -> System.out.println("quit - quit playing chess");
                case "help" ->
                        System.out.println("help - print all available actions\nhelp <ACTION> - learn about action");
                default -> System.out.printf("unknow command %s\n", response[1]);
            }
        } else if (userState.equals(STATE.LOGGED_IN)) {
            switch (response[1]) {
                case "create" -> System.out.println("create <NAME> - create a new game with the given name");
                case "list" -> System.out.println("list - list all games and their IDs");
                case "join" ->
                        System.out.println("join <ID> [WHITE|BLACK] - join a game as white or black, or let the server assign a color");
                case "observe" -> System.out.println("observe <ID> - watch a game in progress");
                case "logout" -> System.out.println("logout - log out");
                case "quit" -> System.out.println("quit - quit playing chess");
                case "help" ->
                        System.out.println("help - print all available actions\nhelp <ACTION> - learn about action");
                default -> System.out.printf("unknown command %s\n", response[1]);
            }
        } else if (userState.equals(STATE.IN_GAME)) {
            switch (response[1]) {
                case "leave" -> System.out.println("leave - leave game");
                case "help" ->
                        System.out.println("help - print all available actions\nhelp <ACTION> - learn about action");
                case "redraw" -> System.out.println("redraw - Refreshes the chessboard");
                case "resign" -> System.out.println("resign - forfit the game, other player wins");
                case "highlight" -> System.out.println("highlight <pos> - Highlights possible moves by piece at " +
                        "position <pos> (in the format of letter number, i.e. a1, c4, etc.)");
                case "move" -> System.out.println("move <startPos> <endPos> [n|b|r|q] - move piece at " +
                        "<startPos> to <endPos> if it is a valid move. Optional arg for promotions.");
                default -> System.out.printf("unknown command %s\n", response[1]);
            }
        }
    }
}
