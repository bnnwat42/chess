package websocket;

import com.google.gson.Gson;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.*;
import websocket.commands.UserGameCommand;
import websocket.messages.ServerMessage;

import javax.management.Notification;
import java.io.IOException;
import java.net.URI;

public class WebSocketFacade extends Endpoint {

    private final Session session;
    private ServerMessage serverMsg;

    public WebSocketFacade(String host, int port) throws Exception {
        try {
            URI uri = new URI("ws://" + host + ":" + port + "/ws");
            WebSocketContainer container = ContainerProvider.getWebSocketContainer();
            this.session = container.connectToServer(this, uri);

            //Incoming messages
            this.session.addMessageHandler(String.class, msg -> {
                ServerMessage serverMessage = new Gson().fromJson(msg, ServerMessage.class);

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

    public void quit(String authToken, int gameId) throws Exception {
        sendCommand(new UserGameCommand(UserGameCommand.CommandType.LEAVE, authToken, gameId));
    }

    //Required for endpoint
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }

}
