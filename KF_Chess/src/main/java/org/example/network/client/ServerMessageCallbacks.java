package org.example.network.client;

interface ServerMessageCallbacks {

    void onLoginSuccess();

    void requestJoinMatch(String roomId);
}
