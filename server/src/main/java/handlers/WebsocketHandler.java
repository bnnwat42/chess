package handlers;

import com.google.gson.Gson;
import dataaccess.sql.SQLAuthDAO;
import exceptions.DataAccessException;
import websocket.commands.UserGameCommand;

public class WebsocketHandler {

    public SQLAuthDAO authAccess;

    public WebsocketHandler() {

    }

    public void handleRequest(String message) {
        System.out.println(message);
        Gson gson = new Gson();
        UserGameCommand userDeserialize = gson.fromJson(message, UserGameCommand.class);

        try{
            authorize(userDeserialize.getAuthToken());
        } catch (Exception e){
            //TODO: HANDLE EXCEPTION
        }

        switch (userDeserialize.getCommandType()) {
            case (CONNECT):
                connectUser();
                break;
            case null, default:
        }
    }

    private void authorize(String authId){
        try {
            authAccess.getAuth(authId);
        } catch (DataAccessException e) {
            throw new RuntimeException(e);
        } catch (Exception e){
            throw new Exception((e))
        }
    }

    private void connectUser(){

    }

}
