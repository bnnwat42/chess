package websocket;

import chess.ChessGame;
import chess.InvalidMoveException;
import com.google.gson.Gson;
import dataaccess.interfaces.AuthDAO;
import dataaccess.interfaces.GameDAO;
import dataaccess.sql.SQLAuthDAO;
import dataaccess.sql.SQLGameDAO;
import exceptions.DataAccessException;
import exceptions.UnauthorizedException;
import io.javalin.websocket.*;
import model.AuthData;
import model.GameData;
import org.eclipse.jetty.server.session.SessionData;
import org.jetbrains.annotations.NotNull;
import server.Server;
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
    public void handleClose(@NotNull WsCloseContext ctx) throws Exception {
        System.out.println("Connection closed");
        //Inform all subscribers the person has left
    }

    @Override
    public void handleConnect(@NotNull WsConnectContext ctx) throws Exception {
        System.out.println("Connection open");
        ctx.enableAutomaticPings();
    }

    @Override
    public void handleMessage(@NotNull WsMessageContext ctx) throws Exception {
        UserGameCommand userCommand = new Gson().fromJson(ctx.message(), UserGameCommand.class);
        //var connection = new SessionConnection(ctx.session);

        SessionInfo playerSesh = null;
        try {
            AuthData playerData = authAccess.getAuth(userCommand.getAuthToken());
            playerSesh = new SessionInfo(ctx.session, playerData);
        } catch (DataAccessException e) {
            //TODO: Send error message back if non-existent
            sendError(new SessionInfo(ctx.session, null), e.getMessage());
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
                String playerName = authAccess.getAuth(command.getAuthToken()).username();
                NotificationMessage message = new NotificationMessage(playerName + " is observing.");
                altertOthersUpdateConnector(command, sesh, message);
            }
        } catch (DataAccessException e) {
            sendError(sesh, "Could not find player and/or game. Please check inputs");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        try {
            String playerName = authAccess.getAuth(command.getAuthToken()).username();
            NotificationMessage message = new NotificationMessage(playerName + " has joined.");
            altertOthersUpdateConnector(command, sesh, message);
        } catch (DataAccessException e) {
            sendError(sesh, "Could not find player and/or game. Please check inputs");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void altertOthersUpdateConnector(UserGameCommand command, SessionInfo sesh, NotificationMessage message) throws DataAccessException, IOException {
        for (SessionInfo session : connections.get(command.getGameID())) {
            if (Objects.equals(session.auth().authToken(), command.getAuthToken())) {
                ChessGame game = gameAccess.getGame(command.getGameID()).game();
                GameMessage msg = new GameMessage(game);
                sendMessage(sesh, msg);
            } else {
                sendMessage(session, message);
            }
        }
    }

    private boolean isPlayer(UserGameCommand command) throws DataAccessException {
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

    private void sendMessage(SessionInfo sesh, ServerMessage msg) throws IOException {
        String msgJson = new Gson().toJson(msg);
        sesh.session().getRemote().sendString(msgJson);
    }

    private void makeMove(UserGameCommand command, SessionInfo sesh) throws DataAccessException, IOException, InvalidMoveException {
        //validate they're a player
        GameData gameData = gameAccess.getGame(command.getGameID());
        if (!isPlayer(command)) {
            throw new UnauthorizedException();
        }
        //Update positon
        gameData.game().makeMove(command.getMove());
        gameAccess.updateGame(gameData);
        //Rebroadcast the board
        GameMessage gameMessage = new GameMessage(gameAccess.getGame(command.getGameID()).game());
        broadcastMessage(connections.get(command.getGameID()), gameMessage);
    }

    private void leaveGame(UserGameCommand command, SessionInfo sesh) throws IOException {
        for (ArrayList<SessionInfo> seshData : connections.values()) {
            if (seshData.remove(sesh)) {
                NotificationMessage notificaiton = new NotificationMessage(sesh.auth().username() + " has left");
                broadcastMessage(seshData, notificaiton);
            }
        }
    }

    private void resign(UserGameCommand command, SessionInfo sesh) throws IOException {
        //TODO: Update as game loss
        leaveGame(command, sesh);
    }
}
