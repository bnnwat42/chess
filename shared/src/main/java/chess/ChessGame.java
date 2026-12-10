package chess;

import java.util.ArrayList;
import java.util.Collection;

import static chess.ChessPiece.PieceType.*;

/**
 * A class that can manage a chess game, making moves on a board
 * <p>
 * Note: You can add to this class, but you may not alter
 * signature of the existing methods.
 */
public class ChessGame {

    private ChessBoard myBoard;
    private TeamColor teamTurn;
    private boolean gameOver;

    public ChessGame() {
        myBoard = new ChessBoard();
        teamTurn = TeamColor.WHITE;
        myBoard.resetBoard();
        gameOver = false;
    }

    public boolean getGameOver() {
        return gameOver;
    }

    public void endGame() {
        gameOver = true;
    }

    @Override
    public int hashCode() {
        return (myBoard.hashCode() * 31 + 1) * (teamTurn.hashCode() * 71 + 1);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        } else if (obj instanceof chess.ChessGame objGame) {
            return myBoard.equals(objGame.getBoard()) && teamTurn.equals(objGame.getTeamTurn());
        }
        return false;
    }

    /**
     * @return Which team's turn it is
     */
    public TeamColor getTeamTurn() {
        return teamTurn;
    }

    /**
     * Sets which teams turn it is
     *
     * @param team the team whose turn it is
     */
    public void setTeamTurn(TeamColor team) {
        teamTurn = team;
    }

    /**
     * Enum identifying the 2 possible teams in a chess game
     */
    public enum TeamColor {
        WHITE,
        BLACK
    }

    /**
     * Gets all valid moves for a piece at the given location
     *
     * @param startPosition the piece to get valid moves for
     * @return Set of valid moves for requested piece, or null if no piece at
     * startPosition
     */
    public Collection<ChessMove> validMoves(ChessPosition startPosition) {
        if (myBoard.getPiece(startPosition) == null) {
            return null;
        }
        ChessPiece myPiece = myBoard.getPiece(startPosition);
        Collection<ChessMove> potentialMoves = myPiece.pieceMoves(myBoard, startPosition);
        Collection<ChessMove> realMoves = new ArrayList<>();
        for (ChessMove move : potentialMoves) {
            ChessBoard testBoard = new ChessBoard(myBoard, move);
            if (!testBoard.isInCheck(myPiece.getTeamColor())) {
                realMoves.add(move);
            }
        }
        return realMoves;
    }

    /**
     * Makes a move in the chess game
     *
     * @param move chess move to perform
     * @throws InvalidMoveException if move is invalid
     */
    public void makeMove(ChessMove move) throws InvalidMoveException {
        if (myBoard.getPiece(move.getStartPosition()) == null) {
            throw new InvalidMoveException("No piece in position");
        } else if (myBoard.getPiece(move.getStartPosition()).getTeamColor() != teamTurn) {
            throw new InvalidMoveException("Wrong color");
        }
        Collection<ChessMove> realMoves = validMoves(move.getStartPosition());
        if (realMoves.contains(move)) {
            myBoard = new ChessBoard(myBoard, move);
            teamTurn = (teamTurn == TeamColor.WHITE) ? TeamColor.BLACK : TeamColor.WHITE;
            checkEndGame();
            return;
        }
        throw new InvalidMoveException("Invalid move");
    }

    private void checkEndGame() {
        gameOver = isInStalemate(ChessGame.TeamColor.WHITE) ||
                isInStalemate(ChessGame.TeamColor.BLACK) ||
                isInCheckmate(ChessGame.TeamColor.WHITE) ||
                isInCheckmate(ChessGame.TeamColor.BLACK);
    }

    /**
     * Determines if the given team is in check
     *
     * @param teamColor which team to check for check
     * @return True if the specified team is in check
     */
    public boolean isInCheck(TeamColor teamColor) {
        //We go through each piece and pretend the king is one of them. If it can take an enemy piece
        //of the corresponding piece, we know the corresponding piece can also take it
        return myBoard.isInCheck(teamColor);
    }

    /**
     * Determines if the given team is in checkmate
     *
     * @param teamColor which team to check for checkmate
     * @return True if the specified team is in checkmate
     */
    public boolean isInCheckmate(TeamColor teamColor) {
        return myBoard.isInCheckmate(teamColor);
    }

    /**
     * Determines if the given team is in stalemate, which here is defined as having
     * no valid moves while not in check.
     *
     * @param teamColor which team to check for stalemate
     * @return True if the specified team is in stalemate, otherwise false
     */
    public boolean isInStalemate(TeamColor teamColor) {
        //Check if all possible king positions
        return myBoard.isInStalemate(teamColor);
    }

    /**
     * Sets this game's chessboard to a given board
     *
     * @param board the new board to use
     */
    public void setBoard(ChessBoard board) {
        myBoard = new ChessBoard(board);
    }

    /**
     * Gets the current chessboard
     *
     * @return the chessboard
     */
    public ChessBoard getBoard() {
        return myBoard;
    }
}
