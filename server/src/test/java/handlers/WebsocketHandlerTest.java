package handlers;

import chess.ChessMove;
import chess.ChessPiece;
import chess.ChessPosition;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebsocketHandlerTest {

    WebsocketHandler handler = new WebsocketHandler();

    @Test
    void handleRequest() {
        ChessMove move = new ChessMove(new ChessPosition(1, 1), new ChessPosition(3, 3), ChessPiece.PieceType.ROOK);
        MakeMoveCommand request = new MakeMoveCommand(UserGameCommand.CommandType.CONNECT, "123", 1, move);

        handler.handleRequest();
    }

}