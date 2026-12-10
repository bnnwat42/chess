package ui;

import chess.*;

import java.util.ArrayList;
import java.util.Collection;

import static java.lang.Math.abs;


public class BoardRenderer {
    public static void renderBoard(ChessGame game, ChessGame.TeamColor color) {
        ChessBoard board = game.getBoard();
        boolean isBlack = color == ChessGame.TeamColor.BLACK;

        renderFileBar(isBlack);

        for (int i = 0; i < 8; i++) {
            int rank = isBlack ? i + 1 : 8 - i;
            System.out.print(EscapeSequences.SET_BG_COLOR_BLACK +
                    EscapeSequences.SET_TEXT_COLOR_WHITE + " " + (rank) + " ");
            for (int j = 0; j < 8; j++) {
                int file = isBlack ? 8 - j : j + 1;
                if ((i + j) % 2 == 1) {
                    System.out.print(EscapeSequences.SET_BG_COLOR_GREY);
                } else {
                    System.out.print(EscapeSequences.SET_BG_COLOR_LIGHT_GREY);
                }
                ChessPiece piece = board.getPiece(new ChessPosition(rank, file));
                if (piece == null) {
                    System.out.print("   ");
                } else {
                    System.out.print(convertPiece(piece));
                }

            }
            System.out.print(EscapeSequences.SET_BG_COLOR_BLACK + EscapeSequences.SET_TEXT_COLOR_WHITE);
            System.out.println(" " + (i + 1) + " " + EscapeSequences.RESET_BG_COLOR);
        }
        renderFileBar(isBlack);
    }

    public static void renderHighlight(ChessGame game, ChessPosition position, ChessGame.TeamColor color) {
        ChessBoard board = game.getBoard();
        ChessPiece chessPiece = board.getPiece(position);
        if (chessPiece == null) {
            renderBoard(game, color);
            return;
        }
        Collection<ChessMove> moves = chessPiece.pieceMoves(board, position);
        ArrayList<ChessPosition> positions = new ArrayList<ChessPosition>();
        for (ChessMove move : moves) {
            positions.add(move.getEndPosition());
        }

        boolean isBlack = color == ChessGame.TeamColor.BLACK;

        renderFileBar(isBlack);

        for (int i = 0; i < 8; i++) {
            int rank = isBlack ? i + 1 : 8 - i;
            System.out.print(EscapeSequences.SET_BG_COLOR_BLACK +
                    EscapeSequences.SET_TEXT_COLOR_WHITE + " " + (rank) + " ");
            for (int j = 0; j < 8; j++) {
                int file = isBlack ? 8 - j : j + 1;
                System.out.print(backgroundHighlight(positions, rank, file));
                ChessPiece piece = board.getPiece(new ChessPosition(rank, file));
                if (piece == null) {
                    System.out.print("   ");
                } else {
                    System.out.print(convertPiece(piece));
                }

            }
            System.out.print(EscapeSequences.SET_BG_COLOR_BLACK + EscapeSequences.SET_TEXT_COLOR_WHITE);
            System.out.println(" " + (i + 1) + " " + EscapeSequences.RESET_BG_COLOR);
        }
        renderFileBar(isBlack);
    }

    private static String backgroundHighlight(ArrayList<ChessPosition> positions, int i, int j) {
        for (ChessPosition pos : positions) {
            if (pos.getRow() == i && pos.getColumn() == j) {
                positions.remove(pos);
                if ((i + j) % 2 == 1) {
                    return EscapeSequences.SET_BG_COLOR_DARK_GREEN;
                } else {
                    return EscapeSequences.SET_BG_COLOR_GREEN;
                }
            }
        }
        if ((i + j) % 2 == 1) {
            return EscapeSequences.SET_BG_COLOR_GREY;
        } else {
            return EscapeSequences.SET_BG_COLOR_LIGHT_GREY;
        }
    }

    private static void renderFileBar(boolean isBlack) {
        System.out.print(EscapeSequences.SET_TEXT_COLOR_WHITE + EscapeSequences.SET_BG_COLOR_BLACK + EscapeSequences.ERASE_SCREEN);
        System.out.print("   ");
        if (!isBlack) {
            for (int i = 7; i >= 0; --i) {
                System.out.print(" " + (char) (104 - abs(i)) + " ");
            }
        } else {
            for (int i = 0; i < 8; i++) {
                System.out.print(" " + (char) (104 - abs(i)) + " ");
            }
        }
        System.out.println("   " + EscapeSequences.RESET_BG_COLOR);
    }

    private static String convertPiece(ChessPiece piece) {
        if (piece.getTeamColor() == ChessGame.TeamColor.BLACK) {
            return EscapeSequences.SET_TEXT_COLOR_BLACK +
                    switch (piece.toString()) {
                        case "p" -> EscapeSequences.BLACK_PAWN;
                        case "r" -> EscapeSequences.BLACK_ROOK;
                        case "n" -> EscapeSequences.BLACK_KNIGHT;
                        case "b" -> EscapeSequences.BLACK_BISHOP;
                        case "q" -> EscapeSequences.BLACK_QUEEN;
                        case "k" -> EscapeSequences.BLACK_KING;
                        default -> throw new IllegalStateException("Unexpected value: " + piece.toString());
                    };
        } else {
            return EscapeSequences.SET_TEXT_COLOR_WHITE +
                    switch (piece.toString()) {
                        case "P" -> EscapeSequences.WHITE_PAWN;
                        case "R" -> EscapeSequences.WHITE_ROOK;
                        case "N" -> EscapeSequences.WHITE_KNIGHT;
                        case "B" -> EscapeSequences.WHITE_BISHOP;
                        case "Q" -> EscapeSequences.WHITE_QUEEN;
                        case "K" -> EscapeSequences.WHITE_KING;
                        default -> throw new IllegalStateException("Unexpected value: " + piece.toString());
                    };
        }
    }
}
