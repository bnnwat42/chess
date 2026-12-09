package handlers;

import com.google.gson.Gson;
import dataaccess.sql.SQLAuthDAO;
import exceptions.DataAccessException;
import websocket.commands.UserGameCommand;

public class WebsocketHandler {

    public SQLAuthDAO authAccess;

    public WebsocketHandler() {

    }

    public String handleRequest(String message) {
        System.out.println(message);
        Gson gson = new Gson();
        UserGameCommand userDeserialize = gson.fromJson(message, UserGameCommand.class);

        try {
            authAccess.getAuth(userDeserialize.getAuthToken());
        } catch (DataAccessException e) {
            //TODO: Send error message back
        }

        switch (userDeserialize.getCommandType()) {
            case CONNECT:
                connectUser();
                break;
            case MAKE_MOVE:
                makeMove();
                break;
            case LEAVE:
                leaveGame();
                break;
            case RESIGN:
                resign();
                break;
            case null, default:
        }
    }

    private void authorize(String authId){
        try {
        } catch (DataAccessException e) {
            throw new RuntimeException(e);
        } catch (Exception e){
            throw new Exception((e))
        }
    }

    private void connectUser(){

    }

    private void makeMove(){

    }

    private void leaveGame(){

    }

    private void resign(){

    }

}
