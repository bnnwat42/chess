package websocket;

import chess.ChessGame;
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

    private SQLAuthDAO authAccess;
    private SQLGameDAO gameAccess;

    public WebsocketHandler() throws DataAccessException {
        connections = new HashMap<>(); //Integer, ArrayList<SessionInfo>
        authAccess = new SQLAuthDAO();
        gameAccess = new SQLGameDAO();
    }

    @Override
    public void handleClose(@NotNull WsCloseContext ctx) {
        System.out.println("Connection closed");
        //Inform all subscribers the person has left
        for (int i : connections.keySet()) {
            ArrayList<SessionInfo> sessions = connections.get(i);
            for (SessionInfo sesh : sessions) {
                if (Objects.equals(sesh.session(), ctx.session)) {
                    sessions.remove(sesh);
                }
            }
            if (sessions.isEmpty()) {
                connections.remove(i);
            }
        }

    }

    @Override
    public void handleConnect(@NotNull WsConnectContext ctx) {
        System.out.println("Connection open");
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(@NotNull WsMessageContext ctx) {
        UserGameCommand userCommand = new Gson().fromJson(ctx.message(), UserGameCommand.class);
        //var connection = new SessionConnection(ctx.session);

        SessionInfo playerSesh = null;
        try {
            AuthData playerData;
            synchronized (authAccess) {
                playerData = authAccess.getAuth(userCommand.getAuthToken());
            }
            playerSesh = new SessionInfo(ctx.session, playerData);
        } catch (DataAccessException e) {
            //TODO: Send error message back if non-existent
            sendError(new SessionInfo(ctx.session, null), e.getMessage());
            return;
        } catch (UnauthorizedException e) {
            sendError(new SessionInfo(ctx.session, null), "Unauthroized user, please login.");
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
            sendError(playerSesh, "errorMessage: User is not a player in game");
        } catch (Exception e) {
            sendError(playerSesh, e.getMessage());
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

    //Keys are game IDs, values are array of subscribers
    HashMap<Integer, ArrayList<SessionInfo>> connections;

    void connectUser(UserGameCommand command, SessionInfo sesh) {
        if (!connections.containsKey(command.getGameID())) {
            connections.put(command.getGameID(), new ArrayList<>());
        }
        connections.get(command.getGameID()).add(sesh);
        //Check if they are a player, if not, they are an observer
        try {
            if (!isPlayer(command)) {
                String playerName;
                synchronized (authAccess) {
                    playerName = authAccess.getAuth(command.getAuthToken()).username();
                }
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
            String playerName;
            synchronized (authAccess) {
                playerName = authAccess.getAuth(command.getAuthToken()).username();
            }
            NotificationMessage message = new NotificationMessage(playerName + " has joined.");
            alertOfNewSubscriber(command, sesh, message);
        } catch (DataAccessException e) {
            sendError(sesh, "Could not find player and/or game. Please check inputs");
            return;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void alertOfNewSubscriber(UserGameCommand command, SessionInfo sesh, NotificationMessage message) throws DataAccessException, IOException {
        ChessGame game;
        synchronized (gameAccess) {
            game = gameAccess.getGame(command.getGameID()).game();
        }
        GameMessage msg = new GameMessage(game);
        notifyOthers(connections.get(command.getGameID()), sesh, message);
        sendMessage(sesh, new GameMessage(game));

//        for (SessionInfo session : connections.get(command.getGameID())) {
//            if (Objects.equals(session.auth().authToken(), command.getAuthToken())) {
//                ChessGame game = gameAccess.getGame(command.getGameID()).game();
//                GameMessage msg = new GameMessage(game);
//                sendMessage(sesh, msg);
//            } else {
//                sendMessage(session, message);
//            }
//        }
    }

    private boolean isPlayer(UserGameCommand command) throws DataAccessException {
        GameData gameData;
        synchronized (gameAccess) {
            gameData = gameAccess.getGame(command.getGameID());
        }
        String userName;
        synchronized (authAccess) {
            userName = authAccess.getAuth(command.getAuthToken()).username();
        }
        return Objects.equals(gameData.whiteUsername(), userName) ||
                Objects.equals(gameData.blackUsername(), userName);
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
        //validate they're a player
        GameData gameData;
        synchronized (gameAccess) {
            gameData = gameAccess.getGame(command.getGameID());
        }
        if (!isPlayer(command)) {
            sendError(sesh, "You are not a player, please check you are playing.");
            return;
        } else if (gameIsOver(gameData)) {
            sendError(sesh, "Can not make move, game is over.");
            return;
        }
        //Update positon
        gameData.game().makeMove(command.getMove());
        synchronized (gameAccess) {
            gameAccess.updateGame(gameData);
        }
        //Rebroadcast the board
        GameMessage gameMessage;
        synchronized (gameAccess) {
            gameMessage = new GameMessage(gameAccess.getGame(command.getGameID()).game());
        }
        broadcastMessage(connections.get(command.getGameID()), gameMessage);
        NotificationMessage notification = new NotificationMessage(command.getMove().toString());
        notifyOthers(connections.get(command.getGameID()), sesh, notification);
        if (gameIsOver(gameData)) {
            if (gameData.game().isInStalemate(ChessGame.TeamColor.WHITE) ||
                    gameData.game().isInStalemate(ChessGame.TeamColor.BLACK)) {
                NotificationMessage notificationMessage = new NotificationMessage("Stalemate. Its a draw.");
                broadcastMessage(connections.get(command.getGameID()), notificationMessage);
            } else {
                NotificationMessage notificationMessage = new NotificationMessage("Checkmate. Winner: " + (gameData.game().isInCheckmate(ChessGame.TeamColor.BLACK) ? "white" : "black"));
                broadcastMessage(connections.get(command.getGameID()), notificationMessage);
            }
        }
    }

    private boolean gameIsOver(GameData gameData) {
        return gameData.game().getGameOver();
    }

    private void leaveGame(UserGameCommand command, SessionInfo sesh) throws IOException {
        for (ArrayList<SessionInfo> seshData : connections.values()) {
            if (seshData.remove(sesh)) {
                NotificationMessage notificaiton = new NotificationMessage(sesh.auth().username() + " has left");
                broadcastMessage(seshData, notificaiton);
            }
        }
    }

    private void resign(UserGameCommand command, SessionInfo sesh) throws IOException, DataAccessException {
        //TODO: Update as game loss
        GameData gameData;
        synchronized (gameAccess) {
            gameData = gameAccess.getGame(command.getGameID());
        }
        if (!isPlayer(command)) {
            sendError(sesh, "You are not a player, please check you are playing.");
            return;
        } else if (gameIsOver(gameData)) {
            sendError(sesh, "Can not resign, game is over.");
            return;
        }
        gameData.game().endGame();
        synchronized (gameAccess) {
            gameAccess.updateGame(gameData);
        }
        synchronized (authAccess) {
            if (Objects.equals(gameData.blackUsername(), authAccess.getAuth(command.getAuthToken()).username())) {
                NotificationMessage notificationMessage = new NotificationMessage("Black resigns. White wins");
                broadcastMessage(connections.get(command.getGameID()), notificationMessage);
            } else if (Objects.equals(gameData.whiteUsername(), authAccess.getAuth(command.getAuthToken()).username())) {
                NotificationMessage notificationMessage = new NotificationMessage("White resigns. Black wins");
                broadcastMessage(connections.get(command.getGameID()), notificationMessage);
            }
        }

        for (ArrayList<SessionInfo> seshData : connections.values()) {
            seshData.remove(sesh);
        }
    }
}
