package org.nodroid.search;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.RemoteException;

import java.util.ArrayList;
import java.util.List;

/** One short-lived binding per request. All completions are delivered on the UI thread. */
final class ProposalClient implements ServiceConnection {
    interface Callback {
        void complete(SearchEngine.Proposal proposal, String error);
    }

    private final Context context;
    private final Bundle input = new Bundle();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Messenger replies = new Messenger(new Handler(Looper.getMainLooper(), this::receive));
    private Callback callback;
    private boolean bound;

    private ProposalClient(Context context, Callback callback) {
        this.context = context.getApplicationContext();
        this.callback = callback;
    }

    static void propose(Context context, List<String> labels, String request,
                        String currentProgram, Callback callback) {
        ProposalClient client = new ProposalClient(context, callback);
        client.input.putStringArrayList("labels", new ArrayList<>(labels));
        client.input.putString("request", request);
        client.input.putString("program", currentProgram);
        try {
            client.bound = client.context.bindService(new Intent(context, ProposalService.class),
                    client, Context.BIND_AUTO_CREATE);
        } catch (SecurityException unavailable) {
            client.fail();
            return;
        }
        if (client.bound) client.main.postDelayed(client::fail, 8000);
        else client.fail();
    }

    @Override public void onServiceConnected(ComponentName name, IBinder binder) {
        if (callback == null) return;
        Message request = Message.obtain();
        request.setData(input);
        request.replyTo = replies;
        try {
            new Messenger(binder).send(request);
        } catch (RemoteException disconnected) {
            fail();
        }
    }

    @Override public void onServiceDisconnected(ComponentName name) { fail(); }
    @Override public void onBindingDied(ComponentName name) { fail(); }
    @Override public void onNullBinding(ComponentName name) { fail(); }

    private boolean receive(Message message) {
        Bundle data = message.getData();
        String error = data.getString("error");
        finish(error == null ? new SearchEngine.Proposal(data.getString("program"),
                data.getString("query"), data.getString("summary"), data.getString("evidence")) : null, error);
        return true;
    }

    private void fail() {
        finish(null, "Could not check this change. Try again.");
    }

    private void finish(SearchEngine.Proposal result, String error) {
        if (callback == null) return;
        Callback once = callback;
        callback = null;
        main.removeCallbacksAndMessages(null);
        if (bound) context.unbindService(this);
        once.complete(result, error);
    }
}
