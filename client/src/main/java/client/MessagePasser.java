package client;

import chess.ChessGame;

public interface MessagePasser {
    public void updateGame(ChessGame game);

    public void notification(String message);

    public void passError(String message);
}
