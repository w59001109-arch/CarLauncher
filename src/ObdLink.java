package tw.hrv.v9;

import android.bluetooth.*;
import android.content.Context;
import android.os.*;
import java.io.*;
import java.util.UUID;

final class ObdLink implements Closeable, Elm327.Timeout {
    private static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private volatile BluetoothSocket socket;
    private volatile boolean closed;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private final Runnable abort=this::close;

    Elm327 open(Context ctx,String address)throws IOException{
        BluetoothDevice device=ObdDevices.selected(ctx,address);
        socket=device.createRfcommSocketToServiceRecord(SPP);
        arm(6500);
        try{
            socket.connect();
            return new Elm327(socket.getInputStream(),socket.getOutputStream(),this);
        }finally{cancel();}
    }

    @Override public void arm(int millis)throws IOException{
        if(closed){close();throw new IOException("停止連線");}
        timer.postDelayed(abort,millis);
    }
    @Override public void cancel(){timer.removeCallbacks(abort);}
    boolean isClosed(){return closed;}
    @Override public void close(){
        closed=true;
        cancel();
        BluetoothSocket s=socket;
        if(s!=null)try{s.close();}catch(IOException ignored){}
    }
}
