package tw.hrv.v9;

import android.bluetooth.*;
import android.content.*;
import android.os.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.io.*;

final class ObdLink implements Closeable {
    private static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private volatile BluetoothSocket socket;
    private volatile boolean closed;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private InputStream input;
    private OutputStream output;
    private final Runnable abort=this::close;

    void open(Context ctx)throws IOException{
        BluetoothManager bt=ctx.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter=bt==null?null:bt.getAdapter();
        if(adapter==null || !adapter.isEnabled())throw new IOException("藍牙未開啟");
        BluetoothDevice device=null;
        for(BluetoothDevice item:adapter.getBondedDevices()){
            if(!"OBDII".equalsIgnoreCase(item.getName()))continue;
            if(device!=null)throw new IOException("有多個 OBDII 裝置");
            device=item;
        }
        if(device==null)throw new IOException("找不到已配對的 OBDII");
        socket=device.createRfcommSocketToServiceRecord(SPP);
        if(closed){close();throw new IOException("停止連線");}
        timer.postDelayed(abort,6500);
        try{
            socket.connect();
            input=socket.getInputStream();
            output=socket.getOutputStream();
        }finally{timer.removeCallbacks(abort);}
    }
    // Fixed adapter identification, supply voltage and SAE service 01 live data only.
    enum Reading {
        DEVICE("ATI"), VOLTS("ATRV"), COOLANT("0105"),
        CHARGE("015B"), BATTERY("019A"), ENGINE_SPEED("010C"), ROAD_SPEED("010D");
        final String query;
        Reading(String value){query=value;}
    }
    String read(Reading item)throws IOException{
        if(closed)throw new IOException("停止連線");
        timer.postDelayed(abort,3500);
        try{
            output.write((item.query+"\r").getBytes(StandardCharsets.US_ASCII));
            output.flush();
            StringBuilder reply=new StringBuilder();
            while(reply.length()<1024){
                int b=input.read();
                if(b<0)break;
                if(b=='>')return reply.toString().trim();
                if(b>=32 && b<=126)reply.append((char)b);
                else if(b==13 || b==10)reply.append('\n');
            }
            throw new IOException("OBDII 回覆中斷");
        }finally{timer.removeCallbacks(abort);}
    }
    boolean isClosed(){return closed;}
    @Override public void close(){
        closed=true;
        timer.removeCallbacks(abort);
        BluetoothSocket s=socket;
        if(s!=null)try{s.close();}catch(IOException ignored){}
    }
}
