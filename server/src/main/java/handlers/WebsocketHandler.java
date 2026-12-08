package handlers;

import com.google.gson.Gson;
import io.javalin.websocket.WsMessageContext;
import websocket.commands.UserGameCommand;

import java.util.Map;

public class WebsocketHandler {

    public WebsocketHandler() {

    }

    public void handleRequest(String message) {
        System.out.println(message);
        Gson gson = new Gson();
        UserGameCommand userDeserialize = gson.fromJson(message, UserGameCommand.class);
        System.out.println(userDeserialize);
    }

}
