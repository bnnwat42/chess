package server;

import exceptions.DataAccessException;
import handlers.GameHandler;
import handlers.UserHandler;
import com.google.gson.Gson;
import exceptions.AlreadyTakenException;
import exceptions.BadRequestException;
import exceptions.UnauthorizedException;
import handlers.WebsocketHandler;
import io.javalin.*;
import io.javalin.http.*;
import io.javalin.websocket.WsConfig;
import io.javalin.websocket.WsMessageContext;
import org.jetbrains.annotations.NotNull;

import java.util.Map;


public class Server {

    private final Javalin javalinObj;
    private UserHandler userHandler;
    private GameHandler gameHandler;
    private WebsocketHandler webHandler;

    public Server() {
        javalinObj = Javalin.create(config -> config.staticFiles.add("web"));
        this.createHandlers();

        // Register your endpoints and exception handlers here.
        javalinObj.delete("/db", context -> clearDatabase(context));
        javalinObj.post("/user", context -> registerUser(context));
        javalinObj.post("/session", context -> loginUser(context));
        javalinObj.delete("/session", context -> logoutUser(context));
        javalinObj.get("/game", context -> listGames(context));
        javalinObj.post("/game", context -> createGame(context));
        javalinObj.put("/game", context -> joinGame(context));
        javalinObj.post("/gameData", context -> getGame(context));

        //Websocket endpoints
        //upgrade connectoin
        javalinObj.ws("/ws", ws -> connectWebsocket(ws));

    }

    private void connectWebsocket(WsConfig ws) {
        ws.onConnect(ctx -> {
            ctx.enableAutomaticPings();
            System.out.println("Upgraded connection");
        });
        ws.onMessage(ctx -> webHandler.handleRequest(ctx.message()));
        ws.onClose(ctx -> System.out.println("Connection closed"));
    }

    private void createHandlers() {
        try {
            userHandler = new UserHandler();
            gameHandler = new GameHandler();
        } catch (DataAccessException e) {
            // Log the error and rethrow or handle gracefully
            System.err.println("Failed to initialize handlers: " + e.getMessage());
            throw new RuntimeException("Failed to initialize database handlers", e);
        }

        // Register exception handler for DataAccessException
        javalinObj.exception(DataAccessException.class, (exception, context) -> {
            context.status(500);
            context.result("Failed to initialize table");
        });
    }

    private void joinGame(@NotNull Context ctx) {
        try {
            gameHandler.joinGame(ctx);
            ctx.status(200);
            ctx.result("{}");
        } catch (Exception e) {
            handleException(ctx, e);
        }
    }

    private void createGame(@NotNull Context ctx) {
        try {
            int id = gameHandler.createGame(ctx);
            ctx.status(200);
            ctx.result(new Gson().toJson(Map.of("gameID", id)));
        } catch (Exception e) {
            handleException(ctx, e);
        }
    }

    private void listGames(Context ctx) {
        try {
            String gameList = gameHandler.listGames(ctx);
            ctx.status(200);
            ctx.result(gameList);
        } catch (Exception e) {
            handleException(ctx, e);
        }
    }

    private void getGame(Context ctx) {
        try {
            String gameData = gameHandler.getGame(ctx);
            ctx.status(200);
            ctx.result(gameData);
        } catch (Exception e) {
            handleException(ctx, e);
        }
    }

    private void logoutUser(Context ctx) {
        try {
            userHandler.logoutUser(ctx);
            ctx.status(200);
            ctx.result("{}");
        } catch (Exception e) {
            handleException(ctx, e);
        }
    }

    private void loginUser(Context ctx) {
        try {
            String newAuth = userHandler.loginUser(ctx);
            ctx.status(200);
            ctx.result(newAuth);
        } catch (Exception e) {
            handleException(ctx, e);
        }
    }

    private void registerUser(Context ctx) {
        try {
            String newAuth = userHandler.registerUser(ctx);
            ctx.status(200);
            ctx.result(newAuth);
        } catch (Exception e) {
            handleException(ctx, e);
        }
    }

    private void clearDatabase(Context ctx) {
        try {
            userHandler.clear();
            gameHandler.clear();
            ctx.status(200);
            ctx.result("{}");
        } catch (Exception e) {
            handleException(ctx, e);
        }
    }

    private void handleException(Context ctx, Exception e) {
        if (e.getClass() == BadRequestException.class) {
            ctx.status(400);
            ctx.result(new Gson().toJson(Map.of("message", "Error: bad request")));
        } else if (e.getClass() == UnauthorizedException.class) {
            ctx.status(401);
            ctx.result(new Gson().toJson(Map.of("message", "Error: unauthorized")));
        } else if (e.getClass() == AlreadyTakenException.class) {
            ctx.status(403);
            ctx.result(new Gson().toJson(Map.of("message", "Error: already taken")));
        } else {
            ctx.status(500);
            ctx.result(new Gson().toJson(Map.of("message", String.format("Error: %s", e))));
        }
    }

    public int run(int desiredPort) {
        javalinObj.start(desiredPort);
        return javalinObj.port();
    }

    public void stop() {
        javalinObj.stop();
    }
}