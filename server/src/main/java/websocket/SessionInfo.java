package websocket;

import model.AuthData;
import org.eclipse.jetty.websocket.api.Session;

public record SessionInfo(Session session, AuthData auth) {
}
