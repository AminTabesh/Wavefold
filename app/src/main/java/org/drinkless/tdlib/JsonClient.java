package org.drinkless.tdlib;

public final class JsonClient {
    public static native int createClientId();
    public static native void send(int clientId, String request);
    public static native String receive(double timeout);
    public static native String execute(String request);
    public interface LogMessageHandler { void onLogMessage(int level, String message); }
    public static native void setLogMessageHandler(int level, LogMessageHandler handler);
}
