package websocket;

import chess.ChessMove;
import client.MessagePasser;
import com.google.gson.Gson;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.GameMessage;
import websocket.messages.NotificationMessage;
import websocket.messages.ServerMessage;

import javax.management.Notification;
import java.io.IOException;
import java.net.URI;

public class WebSocketFacade extends Endpoint {

    private final Session session;
    private ServerMessage serverMsg;

    public WebSocketFacade(String host, int port, MessagePasser client) throws Exception {
        try {
            URI uri = new URI("ws://" + host + ":" + port + "/ws");
            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, uri);

            //Incoming messages
            this.session.addMessageHandler(String.class, msg -> {
                ServerMessage serverMessage = new Gson().fromJson(msg, ServerMessage.class);
                switch (serverMessage.getServerMessageType()) {
                    case LOAD_GAME:
                        GameMessage gameMessage = new Gson().fromJson(msg, GameMessage.class);
                        client.updateGame(gameMessage.getGame());
                        break;
                    case NOTIFICATION:
                        NotificationMessage notificationMessage = new Gson().fromJson(msg, NotificationMessage.class);
                        client.notification(notificationMessage.getMessage());
                        break;
                    case ERROR:
                        ErrorMessage errorMessage = new Gson().fromJson(msg, ErrorMessage.class);
                        client.notification("Error: " + errorMessage.getErrorMessage());
                        break;
                    case null, default:
                }
            });
        } catch (Exception e) {
            throw new Exception(e.getMessage());
        }
    }

    private void sendCommand(UserGameCommand command) throws Exception {
        try {
            String json = new Gson().toJson(command);
            this.session.getBasicRemote().sendText(json);
        } catch (IOException e) {
            throw new Exception(e.getMessage());
        }
    }

    public void connect(String authToken, int gameId) throws Exception {
        sendCommand(new UserGameCommand(UserGameCommand.CommandType.CONNECT, authToken, gameId));
    }

    public void resign(String authToken, int gameId) throws Exception {
        sendCommand(new UserGameCommand(UserGameCommand.CommandType.RESIGN, authToken, gameId));
    }

    public void makeMove(String authToken, int gameId, ChessMove move) throws Exception {
        sendCommand(new UserGameCommand(UserGameCommand.CommandType.MAKE_MOVE, authToken, gameId, move));
    }

    public void leave(String authToken, int gameId) throws Exception {
        sendCommand(new UserGameCommand(UserGameCommand.CommandType.LEAVE, authToken, gameId));
    }

    public void quit(String authToken, int gameId) throws Exception {
        sendCommand(new UserGameCommand(UserGameCommand.CommandType.LEAVE, authToken, gameId));
    }

    //Required for endpoint
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }

}
