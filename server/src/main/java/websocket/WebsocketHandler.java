package websocket;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import com.google.gson.Gson;
import dataaccess.sql.SQLAuthDAO;
import dataaccess.sql.SQLGameDAO;
import exceptions.DataAccessException;
import exceptions.UnauthorizedException;
import io.javalin.websocket.*;
import model.AuthData;
import model.GameData;
import org.jetbrains.annotations.NotNull;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.GameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.NoSuchElementException;
import java.util.Objects;

public class WebsocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {

    private final SQLAuthDAO authAccess;
    private final SQLGameDAO gameAccess;

    //Keys are game IDs, values are array of subscribers
    final HashMap<Integer, ArrayList<SessionInfo>> connections;

    public WebsocketHandler() throws DataAccessException {
        authAccess = new SQLAuthDAO();
        gameAccess = new SQLGameDAO();

        connections = new HashMap<>(); //Integer, ArrayList<SessionInfo>
    }

    @Override
    public void handleClose(@NotNull WsCloseContext ctx) {
        synchronized (connections) {
            for (var entry : connections.entrySet()) {
                int gameID = entry.getKey();
                ArrayList<SessionInfo> sessions = entry.getValue();

                for (SessionInfo sesh : sessions) {
                    if (sesh.session() == ctx.session) {
                        try {
                            var command = new UserGameCommand(
                                    UserGameCommand.CommandType.LEAVE,
                                    sesh.auth().authToken(), gameID);
                            leaveGame(command, sesh);
                        } catch (IOException | DataAccessException e) {
                            System.out.println("Could not leave");
                        }
                        break;
                    }
                }
            }
        }
    }

    @Override
    public void handleConnect(@NotNull WsConnectContext ctx) {
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(@NotNull WsMessageContext ctx) {
        synchronized (connections) {
            UserGameCommand userCommand = new Gson().fromJson(ctx.message(), UserGameCommand.class);

            SessionInfo playerSesh;
            try {
                AuthData playerData = authAccess.getAuth(userCommand.getAuthToken());
                playerSesh = new SessionInfo(ctx.session, playerData);
            } catch (DataAccessException e) {
                sendError(new SessionInfo(ctx.session, null), e.getMessage());
                return;
            } catch (UnauthorizedException e) {
                sendError(new SessionInfo(ctx.session, null), "Unauthorized user, please login.");
                return;
            }

            try {
                switch (userCommand.getCommandType()) {
                    case CONNECT:
                        connectUser(userCommand, playerSesh);
                        break;
                    case MAKE_MOVE:
                        makeMove(userCommand, playerSesh);
                        break;
                    case LEAVE:
                        leaveGame(userCommand, playerSesh);
                        break;
                    case RESIGN:
                        resign(userCommand, playerSesh);
                        break;
                    case null, default:
                }
            } catch (NoSuchElementException e) {
                sendError(playerSesh, "User is not a player in game");
            } catch (Exception e) {
                sendError(playerSesh, e.getMessage());
            }
        }
    }

    private void sendError(SessionInfo sesh, String message) {
        ErrorMessage errorMessage = new ErrorMessage(message);
        try {
            sendMessage(sesh, errorMessage);
        } catch (IOException e) {
            System.out.println("Could not send error to server");
        }
    }

    void connectUser(UserGameCommand command, SessionInfo sesh) {

        if (!connections.containsKey(command.getGameID())) {
            connections.put(command.getGameID(), new ArrayList<>());
        }
        connections.get(command.getGameID()).add(sesh);

        //Check if they are a player, if not, they are an observer
        try {
            if (isNotPlayer(command)) {
                String playerName = authAccess.getAuth(command.getAuthToken()).username();
                NotificationMessage message = new NotificationMessage(playerName + " is observing.");
                alertOfNewSubscriber(command, sesh, message);
                return;
            }
        } catch (DataAccessException e) {
            sendError(sesh, "Could not find player and/or game. Please check inputs");
            return;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        try {
            String playerName = authAccess.getAuth(command.getAuthToken()).username();
            GameData gameData = gameAccess.getGame(command.getGameID());
            String color = Objects.equals(gameData.whiteUsername(), playerName) ? "white" : "black";
            NotificationMessage message = new NotificationMessage(playerName + " has joined as " + color + ".");
            alertOfNewSubscriber(command, sesh, message);
        } catch (DataAccessException e) {
            sendError(sesh, "Could not find player and/or game. Please check inputs");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void alertOfNewSubscriber(UserGameCommand command, SessionInfo sesh,
                                      NotificationMessage message) throws DataAccessException, IOException {
        ChessGame game = gameAccess.getGame(command.getGameID()).game();
        notifyOthers(connections.get(command.getGameID()), sesh, message);

        sendMessage(sesh, new GameMessage(game));
    }

    private boolean isNotPlayer(UserGameCommand command) throws DataAccessException {
        GameData gameData = gameAccess.getGame(command.getGameID());
        String userName = authAccess.getAuth(command.getAuthToken()).username();
        return !Objects.equals(gameData.whiteUsername(), userName) &&
                !Objects.equals(gameData.blackUsername(), userName);
    }

    private void broadcastMessage(ArrayList<SessionInfo> seshData, ServerMessage message) throws IOException {
        for (SessionInfo sesh : seshData) {
            sendMessage(sesh, message);
        }
    }

    private void notifyOthers(ArrayList<SessionInfo> seshData, SessionInfo notifier, ServerMessage message) throws IOException {
        for (SessionInfo sesh : seshData) {
            if (!Objects.equals(sesh, notifier)) {
                sendMessage(sesh, message);
            }
        }
    }

    private void sendMessage(SessionInfo sesh, ServerMessage msg) throws IOException {
        String msgJson = new Gson().toJson(msg);
        sesh.session().getRemote().sendString(msgJson);
    }

    private void makeMove(UserGameCommand command, SessionInfo sesh) throws DataAccessException, IOException, InvalidMoveException {
        //Validate they're a player
        GameData gameData = gameAccess.getGame(command.getGameID());
        if (isNotPlayer(command)) {
            sendError(sesh, "You are not a player, please check you are playing.");
            return;
        } else if (gameIsOver(gameData)) {
            sendError(sesh, "Can not make move, game is over.");
            return;
        } else if (gameData.game().getTeamTurn() == ChessGame.TeamColor.BLACK &&
                Objects.equals(sesh.auth().username(), gameData.whiteUsername()) ||
                gameData.game().getTeamTurn() == ChessGame.TeamColor.WHITE &&
                        Objects.equals(sesh.auth().username(), gameData.blackUsername())) {
            sendError(sesh, "Not your turn");
            return;
        }

        //Update positon
        gameData.game().makeMove(command.getMove());
        gameAccess.updateGame(gameData);
        //Rebroadcast the board

        GameMessage gameMessage = new GameMessage(gameAccess.getGame(command.getGameID()).game());
        broadcastMessage(connections.get(command.getGameID()), gameMessage);
        NotificationMessage notification = new NotificationMessage(
                sesh.auth().username() + " moved " + beutifyMove(command.getMove()));
        notifyOthers(connections.get(command.getGameID()), sesh, notification);
        ChessGame.TeamColor toMove = gameData.game().getTeamTurn();
        String toMoveName = gameData.game().getTeamTurn() == ChessGame.TeamColor.WHITE ? gameData.whiteUsername() : gameData.blackUsername();
        if (gameIsOver(gameData)) {
            if (gameData.game().isInStalemate(toMove)) {
                NotificationMessage notificationMessage = new NotificationMessage("Stalemate. Its a draw.");
                broadcastMessage(connections.get(command.getGameID()), notificationMessage);
            } else {
                NotificationMessage notificationMessage = new NotificationMessage(toMoveName + " is in checkmate.");
                broadcastMessage(connections.get(command.getGameID()), notificationMessage);
            }
        } else if (gameData.game().isInCheck(toMove)) {
            NotificationMessage notificationMessage = new NotificationMessage(toMoveName + " is in check.");
            broadcastMessage(connections.get(command.getGameID()), notificationMessage);
        }
    }

    private String beutifyMove(ChessMove move) {
        char startCol = (char) (move.getStartPosition().getColumn() + 'a' - 1);
        char endCol = (char) (move.getEndPosition().getColumn() + 'a' - 1);

        return startCol + "" + move.getStartPosition().getRow() + " -> " + endCol + "" + move.getEndPosition().getRow();
    }

    private boolean gameIsOver(GameData gameData) {
        return gameData.game().getGameOver();
    }

    private void leaveGame(UserGameCommand command, SessionInfo sesh) throws IOException, DataAccessException {

        GameData gameData = gameAccess.getGame(command.getGameID());

        if (Objects.equals(gameData.blackUsername(), sesh.auth().username())) {
            gameAccess.updateGame(new GameData(gameData.gameID(),
                    gameData.whiteUsername(),
                    null,
                    gameData.gameName(),
                    gameData.game()));
        } else if (Objects.equals(gameData.whiteUsername(), sesh.auth().username())) {
            gameAccess.updateGame(new GameData(gameData.gameID(),
                    null,
                    gameData.blackUsername(),
                    gameData.gameName(),
                    gameData.game()));
        }

        for (ArrayList<SessionInfo> seshData : connections.values()) {
            if (seshData.remove(sesh)) {
                NotificationMessage notificaiton = new NotificationMessage(sesh.auth().username() + " has left");
                broadcastMessage(seshData, notificaiton);
            }
        }
    }

    private void resign(UserGameCommand command, SessionInfo sesh) throws IOException, DataAccessException {
        GameData gameData = gameAccess.getGame(command.getGameID());
        if (isNotPlayer(command)) {
            sendError(sesh, "You are not a player, please check you are playing.");
            return;
        } else if (gameIsOver(gameData)) {
            sendError(sesh, "Can not resign, game is over.");
            return;
        }
        gameData.game().endGame();
        gameAccess.updateGame(gameData);

        NotificationMessage notificationMessage = new NotificationMessage(sesh.auth().username() + " resigned. Game over.");
        broadcastMessage(connections.get(command.getGameID()), notificationMessage);
    }

}
