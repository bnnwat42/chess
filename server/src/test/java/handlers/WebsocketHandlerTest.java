package handlers;

import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import websocket.WebsocketHandler;
import websocket.commands.UserGameCommand;

class WebsocketHandlerTest {

    WebsocketHandler handler = new WebsocketHandler();
    UserGameCommand dummyCommand;

    UserGameCommand createCommand(UserGameCommand.CommandType type) {
        if (type == UserGameCommand.CommandType.MAKE_MOVE) {
            ChessMove move = new ChessMove(new ChessPosition(1, 1), new ChessPosition(3, 3), ChessPiece.PieceType.ROOK);
            return new UserGameCommand(UserGameCommand.CommandType.MAKE_MOVE, "123", 1, move);
        } else {
            return new UserGameCommand(UserGameCommand.CommandType.MAKE_MOVE, "123", 1);
        }
    }

    @Test
    void handleConnectRequest() {
        Gson gson = new Gson();
        String requestStr = gson.toJson(createCommand(UserGameCommand.CommandType.CONNECT));

        handler.handleRequest(requestStr);
    }


}