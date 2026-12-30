package tw.hrv.v9;

import android.content.*;
import android.os.*;
import java.util.Arrays;

final class Car implements ServiceConnection {
    interface Listener { void changed(int[] data, String status); }
    static final int[] FIELDS = {98, 99, 101, 102, 103, 104, 105, 106, 107, 108, 110, 111, 112, 113, 114, 115};
    private static final String CALLBACK = "com.syu.ipc.IModuleCallback";
    private final Context context;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final int[] values = new int[116];
    private IBinder module;
    private boolean bound;
    private Binder receiver;

    Car(Context c, Listener l) {
        context = c;
        listener = l;
        Arrays.fill(values, -1);
    }

    void start() {
        try {
            bound = context.bindService(new Intent("com.syu.ms.toolkit").setPackage("com.syu.ms"),
                    this, Context.BIND_AUTO_CREATE);
        } catch (RuntimeException e) { android.util.Log.w("HRV9","bind",e); }
        if (!bound) listener.changed(values, "車機服務無法連線");
    }

    private Binder callback() {
        Binder cb = new Binder() {
            @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags)
                    throws RemoteException {
                if (code != 1) return super.onTransact(code, data, reply, flags);
                data.enforceInterface(CALLBACK);
                int field = data.readInt();
                int[] ints = data.createIntArray();
                if (ints != null && ints.length > 0) main.post(() -> {
                    if (receiver != this || field < 0 || field >= values.length) return;
                    values[field] = ints[0];
                    listener.changed(values, "已連線");
                });
                if (reply != null) reply.writeNoException();
                return true;
            }
        };
        cb.attachInterface(null, CALLBACK);
        return cb;
    }

    public void onServiceConnected(ComponentName name, IBinder toolkit) {
        Parcel req = Parcel.obtain(), res = Parcel.obtain();
        try {
            req.writeInterfaceToken("com.syu.ipc.IRemoteToolkit");
            req.writeInt(7);
            toolkit.transact(1, req, res, 0);
            res.readException();
            module = res.readStrongBinder();
            if (module == null) throw new RemoteException();
            receiver = callback();
            subscribe(true);
        } catch (RemoteException | RuntimeException e) {
            android.util.Log.w("HRV9","toolkit",e);
            listener.changed(values, "車輛資料暫停");
        } finally { req.recycle(); res.recycle(); }
    }

    // FYT module 7, only subscribe and unsubscribe. No control messages.
    private void subscribe(boolean enable) throws RemoteException {
        for (int id : FIELDS) {
            Parcel p = Parcel.obtain();
            try {
                p.writeInterfaceToken("com.syu.ipc.IRemoteModule");
                p.writeStrongBinder(receiver);
                p.writeInt(id);
                if (enable) p.writeInt(1);
                module.transact(enable ? 3 : 4, p, null, IBinder.FLAG_ONEWAY);
            } finally { p.recycle(); }
        }
    }

    public void onServiceDisconnected(ComponentName name) {
        module = null;
        receiver = null;
        Arrays.fill(values, -1);
        listener.changed(values, "等待車機連線");
    }

    void stop() {
        if (module != null) {
            try { subscribe(false); } catch (RemoteException | RuntimeException ignored) {}
        }
        if (bound) context.unbindService(this);
        bound = false;
        onServiceDisconnected(null);
    }
}
