package client;

import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import server.Server;
import websocket.WebSocketClass;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketClassTest {

    private static Server server;
    private WebSocketClass webSocketClass;
    private static int port;

    @BeforeAll
    public static void init() {
        server = new Server();
        port = server.run(0);
        System.out.println("Started test HTTP server on " + port);
    }

    @AfterAll
    static void stopServer() {
        server.stop();
    }

    @BeforeEach
    public void createWSConnection() {
        assertDoesNotThrow(() -> webSocketClass = new WebSocketClass("localhost", port));
    }

    @Test
    void send() {
        assertDoesNotThrow(() -> webSocketClass.send("Hi there"));
    }

    @Test
    void sendConnectRequest() {
        ChessMove move = new ChessMove(new ChessPosition(1, 1), new ChessPosition(3, 3), ChessPiece.PieceType.ROOK);
        MakeMoveCommand request = new MakeMoveCommand(UserGameCommand.CommandType.CONNECT, "123", 1, move);
        webSocketClass.sendGameCommand(request);
    }
}