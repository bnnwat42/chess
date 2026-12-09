package websocket;

import com.google.gson.Gson;
import dataaccess.sql.SQLAuthDAO;
import dataaccess.sql.SQLGameDAO;
import exceptions.DataAccessException;
import io.javalin.websocket.*;
import model.AuthData;
import org.jetbrains.annotations.NotNull;
import websocket.commands.UserGameCommand;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;

public class WebsocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {

    public SQLAuthDAO authAccess;
    public SQLGameDAO gameAccess;

    public WebsocketHandler() {
        connections = new HashMap<Integer, ArrayList<SessionInfo>>();
        try {
            authAccess = new SQLAuthDAO();
        } catch (DataAccessException e) {
            throw new RuntimeException(e);
        }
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
        }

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
    }

    //Keys are game IDs, values are array of listeners
    HashMap<Integer, ArrayList<SessionInfo>> connections;

    private void connectUser(UserGameCommand command, SessionInfo sesh) {
        if (!connections.containsKey(command.getGameID())) {
            connections.put(command.getGameID(), new ArrayList<>());
        }
        connections.get(command.getGameID()).add(sesh);
        try {
            String playerName = authAccess.getAuth(command.getAuthToken()).username();
            System.out.println(playerName + " has joined.");
        } catch (DataAccessException e) {
            throw new RuntimeException(e);
        }
    }

    private void broadcastMessage(String msg, ArrayList<SessionInfo> seshData) throws IOException {
        for (SessionInfo sesh : seshData) {
            sesh.session().getRemote().sendString(msg);
        }
    }

    private void makeMove(UserGameCommand command, SessionInfo sesh) {

    }

    private void leaveGame(UserGameCommand command, SessionInfo sesh) throws IOException {
        for (ArrayList<SessionInfo> seshData : connections.values()) {
            if (seshData.remove(sesh)) {
                broadcastMessage(sesh.auth().username() + " has left", seshData);
            }
        }
    }

    private void resign(UserGameCommand command, SessionInfo sesh) {

    }
}
