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
import websocket.commands.UserGameCommand;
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
        //Inform all listners the person has left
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
        ServerMessage errorMessage = new ServerMessage(ServerMessage.ServerMessageType.ERROR, e.getMessage());
        sesh.session().getRemote().sendString(new Gson().toJson(errorMessage));

    }

    //Keys are game IDs, values are array of listeners
    HashMap<Integer, ArrayList<SessionInfo>> connections;

    void connectUser(UserGameCommand command, SessionInfo sesh) {
        if (!connections.containsKey(command.getGameID())) {
            connections.put(command.getGameID(), new ArrayList<>());
        }
        connections.get(command.getGameID()).add(sesh);
        try {
            String playerName = authAccess.getAuth(command.getAuthToken()).username();
            ServerMessage message = new ServerMessage(ServerMessage.ServerMessageType.NOTIFICATION, playerName + " has joined.");
            for (SessionInfo session : connections.get(command.getGameID())) {
                if (Objects.equals(session.auth().authToken(), command.getAuthToken())) {
                    ChessGame game = gameAccess.getGame(command.getGameID()).game();
                    broadcastLoad(session, game);
                } else {
                    sendMessage(session, new Gson().toJson(message));
                }
            }
        } catch (DataAccessException e) {
            throw new RuntimeException(e);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void broadcastMessage(ServerMessage.ServerMessageType type, String msg, ArrayList<SessionInfo> seshData) throws IOException {
        ServerMessage message = new ServerMessage(type, msg);
        for (SessionInfo sesh : seshData) {
            sesh.session().getRemote().sendString(new Gson().toJson(message));
        }
    }

    private void broadcastLoad(SessionInfo sesh, ChessGame game) throws IOException {
        ServerMessage msg = new ServerMessage(ServerMessage.ServerMessageType.LOAD_GAME, new Gson().toJson(game));
        sendMessage(sesh, new Gson().toJson(msg));
    }

    private void sendMessage(SessionInfo sesh, String msg) throws IOException {
        sesh.session().getRemote().sendString(msg);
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
        String gameJson = new Gson().toJson(gameAccess.getGame(command.getGameID()));
        broadcastMessage(ServerMessage.ServerMessageType.LOAD_GAME, gameJson, connections.get(command.getGameID()));
    }

    private void leaveGame(UserGameCommand command, SessionInfo sesh) throws IOException {
        for (ArrayList<SessionInfo> seshData : connections.values()) {
            if (seshData.remove(sesh)) {
                broadcastMessage(ServerMessage.ServerMessageType.NOTIFICATION, sesh.auth().username() + " has left", seshData);
            }
        }
    }

    private void resign(UserGameCommand command, SessionInfo sesh) throws IOException {
        //TODO: Update as game loss
        leaveGame(command, sesh);
    }
}
