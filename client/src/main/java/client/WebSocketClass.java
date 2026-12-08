package client;

import com.google.gson.Gson;
import jakarta.websocket.Endpoint;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.*;

import java.net.URI;

public class WebSocketClass extends Endpoint {

    public Session session;

    public WebSocketClass(String host, int port) throws Exception {
        URI uri = new URI("ws://" + host + ":" + port + "/ws");
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        this.session = container.connectToServer(this, uri);

        this.session.addMessageHandler(new MessageHandler.Whole<String>() {
            public void onMessage(String message) {
                System.out.println(message);
            }
        });
    }

    @Override
    public void onOpen(Session session, EndpointConfig endpointConfig) {
    }

    public void send(String msg) throws Exception {
        this.session.getBasicRemote().sendText(msg);
    }

    public void sendGameCommand(UserGameCommand command) {
        Gson gson = new Gson();
        String json = gson.toJson(command);
        System.out.println(json);
    }
}
