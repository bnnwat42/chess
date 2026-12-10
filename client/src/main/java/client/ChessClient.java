package client;

import chess.ChessGame;
import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import model.GameData;
import model.UserData;
import ui.BoardRenderer;
import ui.EscapeSequences;
import websocket.WebSocketFacade;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Scanner;

import static chess.ChessPiece.PieceType.*;

public class ChessClient implements MessagePasser {
    private String userName;
    private STATE userState;
    private String authToken;
    private final ServerFacade facade;
    private WebSocketFacade webFacade;
    private Scanner scanner;
    int activeGameId = -1;
    ChessGame.TeamColor teamColor = null;
    private String host;
    GameData currentGame;
    private int port;

    public ChessClient(String host, int port) {
        userName = null;
        userState = STATE.LOGGED_OUT;
        facade = new ServerFacade(host, port);
        this.host = host;
        this.port = port;
        scanner = new Scanner(System.in);
    }

    public ChessClient() {
        this("localhost", 8080);
    }

    public void serviceLoop() {
        System.out.print(EscapeSequences.SET_TEXT_COLOR_WHITE + EscapeSequences.RESET_BG_COLOR + EscapeSequences.ERASE_SCREEN);
        System.out.println("CS 240 Chess Client!!!");
        renderOptions();

        var response = new String[0];
        while (!userState.equals(STATE.QUIT)) {
            System.out.print("[" + userState + "] >>> ");
            response = scanner.nextLine().split(" ");
            if (userState == STATE.LOGGED_OUT) {
                loggedOutOptions(response);
            } else if (userState == STATE.LOGGED_IN) {
                loggedInOptions(response);
            } else if (userState == STATE.IN_GAME) {
                gameOptions(response);
            } else if (userState == STATE.OBSERVING) {
                observerOptions(response);
            }
        }
        facade.logoutUser(authToken);
    }

    private void observerOptions(String[] response) {
        if (response[0].equalsIgnoreCase("help")) {
            help(response);
        } else if (response[0].equalsIgnoreCase("quit")) {
            try {
                webFacade.leave(authToken, activeGameId);
            } catch (Exception e) {
                System.out.println("Couldn't connect to server");
            }
            activeGameId = -1;
            teamColor = null;
            changeState(STATE.LOGGED_IN);
        } else {
            GameData gameData = null;
            try {
                gameData = facade.getGame(activeGameId);
            } catch (Exception e) {
                System.out.println("Could not find chess game");
            }
            BoardRenderer.renderBoard(gameData.game(), ChessGame.TeamColor.WHITE);
        }
    }

    private void gameOptions(String[] response) {

        switch (response[0].toLowerCase(Locale.ROOT)) {
            case "help":
                playerHelp(response);
                break;
            case "resign":
                resign(response);
                break;
            case "leave":
                leave(response);
                break;
            case "redraw":
                redraw(response);
                break;
            case "highlight":
                highlight(response);
                break;
            case "move":
                move(response);
                break;
            case null, default:
                System.out.println("Invalid command");
                break;
        }
    }

    private void move(String[] response) {
        if (response.length != 3 || response.length != 4) {
            System.out.println("Invalid number of arguments");
            return;
        }
        ChessPosition startPos = extractPosition(response[1]);
        ChessPosition endPos = extractPosition(response[2]);
        if (startPos == null || endPos == null) {
            System.out.println("Invalid position. Please check inputs.");
            return;
        }
        ChessPiece.PieceType promotionPiece = null;
        if (response.length == 4) {
            switch (response[3].toLowerCase(Locale.ROOT)) {
                case "b" -> promotionPiece = BISHOP;
                case "n" -> promotionPiece = KNIGHT;
                case "r" -> promotionPiece = ROOK;
                case "q" -> promotionPiece = QUEEN;
                case null, default -> promotionPiece = null;
            }
        }
        try {
            webFacade.makeMove(authToken, activeGameId, new ChessMove(startPos, endPos, promotionPiece));
        } catch (Exception e) {
            System.out.println("Could not find chess game");
        }
    }

    private void highlight(String[] response) {
        GameData gameData = null;

        if (response.length != 2) {
            System.out.println("Invalid number of arguments");
            return;
        }
        try {
            gameData = facade.getGame(activeGameId);
        } catch (Exception e) {
            System.out.println("Could not find chess game");
        }
        ChessPosition chessPosition = extractPosition(response[1]);
        if (chessPosition == null) {
            System.out.println("Invalid position. Please check inputs.");
            return;
        }
        BoardRenderer.renderHighlight(gameData.game(), chessPosition, teamColor);
    }

    private void redraw(String[] response) {
        GameData gameData = null;
        if (response.length != 1) {
            System.out.println("Invalid number of arguments");
            return;
        }
        try {
            gameData = facade.getGame(activeGameId);
        } catch (Exception e) {
            System.out.println("Could not find chess game");
        }
        BoardRenderer.renderBoard(gameData.game(), teamColor);
    }

    private void leave(String[] response) {
        if (response.length != 1) {
            System.out.println("Invalid number of arguments");
            return;
        }
        try {
            webFacade.quit(authToken, activeGameId);
        } catch (Exception e) {
            System.out.println("Error: Could not connect to server");
        }
        activeGameId = -1;
        teamColor = null;
        changeState(STATE.LOGGED_IN);
    }

    private void resign(String[] response) {
        if (response.length != 1) {
            System.out.println("Invalid number of arguments");
            return;
        }
        try {
            webFacade.resign(authToken, activeGameId);
        } catch (Exception e) {
            System.out.println("Error: Could not connect to server");
        }
        activeGameId = -1;
        teamColor = null;
        changeState(STATE.LOGGED_IN);
    }

    private void playerHelp(String[] response) {
        if (response.length != 2 && response.length != 1) {
            System.out.println("Invalid number of arguments");
            return;
        }
        if (response.length == 1) {
            renderOptions();
        }
        help(response);
    }

    private void loggedInOptions(String[] response) {
        if (response[0].equalsIgnoreCase("help")) {
            help(response);
        } else if (response[0].equalsIgnoreCase("quit")) {
            userState = STATE.QUIT;
        } else if (response[0].equalsIgnoreCase("create")) {
            create(response);
        } else if (response[0].equalsIgnoreCase("list")) {
            list(response);
        } else if (response[0].equalsIgnoreCase("join")) {
            joinOrObserve(response);
        } else if (response[0].equalsIgnoreCase("observe")) {
            joinOrObserve(response);
        } else if (response[0].equalsIgnoreCase("logout")) {
            logout(response);
        } else {
            System.out.println("Invalid command");
        }
    }

    private void joinOrObserve(String[] response) {
        if (response[0].equalsIgnoreCase("join") && response.length != 3) {
            System.out.println("Wrong number of arguments");
            return;
        } else if (response[0].equalsIgnoreCase("observe") && response.length != 2) {
            System.out.println("Wrong number of arguments");
            return;
        }
        ArrayList<GameData> gameList;
        try {
            gameList = facade.listGames(authToken);
        } catch (RuntimeException e) {
            return;
        }

        String numResponse = response[1];
        try {
            int gameNum = Integer.parseInt(numResponse);
            if (gameList.size() < gameNum || gameNum <= 0) {
                System.out.println("Please enter valid game number");
                return;
            }
            GameData game = gameList.get(gameNum - 1);
            if (response[0].equalsIgnoreCase("observe")) {
                activeGameId = gameList.get(gameNum - 1).gameID();
                System.out.println("observing");
                GameData gameData = null;
                changeState(STATE.OBSERVING);
                return;
            }
            joinGameNoNum(gameNum, game, gameList, response[2]);
        } catch (NumberFormatException e) {
            System.out.println("Please enter valid game number");
        } catch (Exception e) {
            System.out.println("Could not connect to server, please try again");
        }
    }

    private void list(String[] response) {
        if (response.length != 1) {
            System.out.println("Wrong number of arguments");
            return;
        }
        ArrayList<GameData> gameList;
        try {
            gameList = facade.listGames(authToken);
        } catch (RuntimeException e) {
            return;
        }
        if (gameList.isEmpty()) {
            System.out.println("No games exist. Please create one.");
        }
        int counter = 1;
        for (GameData game : gameList) {
            System.out.print(counter++ + ". ");
            System.out.print(game.gameName());
            System.out.print(" white: " + game.whiteUsername());
            System.out.println(" black: " + game.blackUsername());
        }
    }

    private void joinGameNoNum(int gameNum, GameData game, ArrayList<GameData> gameList, String color) {

        if (game.blackUsername() != null && game.whiteUsername() != null) {
            System.out.println("Sorry, all spots filled");
            return;
        }
        if (color.equalsIgnoreCase("W") ||
                color.equalsIgnoreCase("white")) {
            if (game.whiteUsername() != null) {
                System.out.println("White already taken. Please choose new color.");
                return;
            }
            try {
                facade.joinGame(authToken, gameList.get(gameNum - 1).gameID(), ChessGame.TeamColor.WHITE);
                teamColor = ChessGame.TeamColor.WHITE;
            } catch (RuntimeException e) {
                return;
            }
        } else if (color.equalsIgnoreCase("B") ||
                color.equalsIgnoreCase("black")) {
            if (game.blackUsername() != null) {
                System.out.println("Black already taken. Please choose new color.");
                return;
            }
            try {
                facade.joinGame(authToken, gameList.get(gameNum - 1).gameID(), ChessGame.TeamColor.BLACK);
                teamColor = ChessGame.TeamColor.BLACK;
            } catch (RuntimeException e) {
                return;
            }
        } else {
            System.out.println("Please enter a valid color");
            return;
        }
        activeGameId = gameList.get(gameNum - 1).gameID();
        System.out.println("joined");
        GameData gameData = null;
        try {
            changeState(STATE.IN_GAME);
        } catch (Exception e) {
            System.out.println("Could not connect to server, please try again.");
        }
    }

    private void create(String[] response) {
        if (response.length != 2) {
            System.out.println("Wrong number of arguments");
            return;
        }
        try {
            facade.createGame(authToken, response[1]);
            System.out.println("Created");
        } catch (RuntimeException e) {
            return;
        }
    }

    private void loggedOutOptions(String[] response) {
        if (response[0].equalsIgnoreCase("help")) {
            help(response);
        } else if (response[0].equalsIgnoreCase("quit")) {
            userState = STATE.QUIT;
        } else if (response[0].equalsIgnoreCase("login")) {
            login(response);
        } else if (response[0].equalsIgnoreCase("register")) {
            register(response);
        } else if (response[0].equalsIgnoreCase("clear")) {
            try {
                facade.clearDatabase();
                System.out.println("Cleared database");
            } catch (RuntimeException e) {
                return;
            }
        } else {
            System.out.println("Invalid command");
        }
    }

    private void logout(String[] response) {
        if (response.length != 1) {
            System.out.println("Wrong number of arguments");
            return;
        }
        try {
            facade.logoutUser(authToken);
            authToken = "";
            userName = "";
            changeState(STATE.LOGGED_OUT);
        } catch (RuntimeException e) {
            return;
        }
    }

    private void login(String[] response) {
        if (response.length != 3) {
            System.out.println("Wrong number of arguments");
            return;
        }
        try {
            String returnedToken = facade.loginUser(new UserData(response[1], response[2], null));
            userName = response[1];
            authToken = returnedToken;
            changeState(STATE.LOGGED_IN);
        } catch (RuntimeException e) {
            return;
        }
    }

    private void register(String[] response) {
        if (response.length != 4) {
            System.out.println("Wrong number of arguments");
            return;
        }
        try {
            String returnedToken = facade.registerUser(new UserData(response[1], response[2], response[3]));
            userName = response[1];
            authToken = returnedToken;
            changeState(STATE.LOGGED_IN);
        } catch (RuntimeException e) {
            return;
        }
    }

    private void help(String[] response) {
        if (response.length == 1) {
            renderOptions();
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
            switch (response[0]) {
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
            switch (response[0]) {
                case "leave" -> System.out.println("leave - leave game");
                case "help" ->
                        System.out.println("help - print all available actions\nhelp <ACTION> - learn about action");
                case "redraw" -> System.out.println("redraw - Refreshes the chessboard");
                case "resign" -> System.out.println("resign - forfit the game, other player wins");
                case "highlight" ->
                        System.out.println("highlight <pos> - Highlights possible moves by piece at position <pos> (in the format of letter number, i.e. a1, c4, etc.)");
                case "move" ->
                        System.out.println("move <startPos> <endPos> [n|b|r|q] - move piece at <startPos> to <endPos> if it is a valid move. Optional arg for promotions.");
                default -> System.out.printf("unknown command %s\n", response[1]);
            }
        }
    }

    private void renderOptions() {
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
        }
    }

    private void changeState(STATE newState) {
        if (newState == STATE.OBSERVING || newState == STATE.IN_GAME) {
            try {
                webFacade = new WebSocketFacade(host, port, this);
                webFacade.connect(authToken, activeGameId);
                userState = newState;
            } catch (Exception e) {
                System.out.println("Error: Could not connect to server");
                activeGameId = -1;
                teamColor = null;
            }
        } else {
            userState = newState;
        }
        renderOptions();
    }

    private ChessPosition extractPosition(String strPos) {
        if (strPos.length() != 2) {
            System.out.println("Enter a valid position please");
            return null;
        }

        strPos = strPos.toLowerCase(Locale.ROOT);
        char letter = strPos.charAt(0);
        char num = strPos.charAt(1);

        if (letter < 'a' || letter > 'h' || num < '1' || num > '8') {
            System.out.println("Enter a valid position please");
            return null;
        }

        return new ChessPosition(num - '1' + 1, letter - 'a' + 1);
    }


    @Override
    public void updateGame(ChessGame game) {
        BoardRenderer.renderBoard(game, teamColor);
    }

    @Override
    public void notification(String message) {
        System.out.println(message);
    }

    @Override
    public void passError(String message) {
        System.out.println(message);
    }
}
