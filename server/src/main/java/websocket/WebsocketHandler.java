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
            sendError(new SessionInfo(ctx.session, null), e);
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
        } catch (Exception e) {
            sendError(playerSesh, e);
        }
    }

    private void sendError(SessionInfo sesh, Exception e) throws IOException {
        ErrorMessage errorMessage = new ErrorMessage(e.getMessage());
        sendMessage(sesh, errorMessage);
    }

    //Keys are game IDs, values are array of subscribers
    HashMap<Integer, ArrayList<SessionInfo>> connections;

    void connectUser(UserGameCommand command, SessionInfo sesh) {
        if (!connections.containsKey(command.getGameID())) {
            connections.put(command.getGameID(), new ArrayList<>());
        }
        connections.get(command.getGameID()).add(sesh);
        try {
            String playerName = authAccess.getAuth(command.getAuthToken()).username();
            NotificationMessage message = new NotificationMessage(playerName + " has joined.");
            for (SessionInfo session : connections.get(command.getGameID())) {
                if (Objects.equals(session.auth().authToken(), command.getAuthToken())) {
                    ChessGame game = gameAccess.getGame(command.getGameID()).game();
                    GameMessage msg = new GameMessage(game);
                    sendMessage(sesh, msg);
                } else {
                    sendMessage(session, message);
                }
            }
        } catch (DataAccessException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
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
        String userName = authAccess.getAuth(command.getAuthToken()).username();
        if (!Objects.equals(gameData.whiteUsername(), userName) &&
                !Objects.equals(gameData.blackUsername(), userName)) {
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
