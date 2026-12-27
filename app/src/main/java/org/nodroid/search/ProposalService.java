package org.nodroid.search;

import android.app.Service;
import android.content.Intent;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;

/** Runs under an isolated UID. It can propose a rule but cannot write the owner's preferences. */
public final class ProposalService extends Service {
    private final Messenger inbox = new Messenger(new Handler(Looper.getMainLooper(), this::process));

    @Override public IBinder onBind(Intent intent) {
        return inbox.getBinder();
    }

    private boolean process(Message message) {
        if (message.replyTo == null) return true;
        Bundle input = message.getData();
        Bundle output = new Bundle();
        try {
            SearchEngine.Proposal candidate = SearchEngine.propose(
                    input.getStringArrayList("labels"), input.getString("request"),
                    input.getString("program"));
            output.putString("program", candidate.program);
            output.putString("query", candidate.query);
            output.putString("summary", candidate.summary);
            output.putString("evidence", candidate.evidence);
        } catch (IllegalArgumentException error) {
            output.putString("error", error.getMessage());
        }
        Message result = Message.obtain();
        result.setData(output);
        try {
            message.replyTo.send(result);
        } catch (RemoteException disconnected) {
            // The owner closed the app. No state was changed.
        }
        return true;
    }
}
