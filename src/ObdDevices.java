package tw.hrv.v9;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import java.io.IOException;
import java.util.*;
import java.util.function.Consumer;

/** No discovery. Resolve only a user-picked address in the current bonded set. */
final class ObdDevices {
    static final class Unavailable extends IOException {
        Unavailable(String message){super(message);}
    }
    static final String ADDRESS="obdAddress";
    static final String ENABLED="obdEnabled";
    static final int REQUEST=2;

    static boolean allowed(Context context){
        return Build.VERSION.SDK_INT<31 ||
                context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;
    }

    static void request(Activity owner){
        owner.requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},REQUEST);
    }

    static void denied(Activity owner){
        new AlertDialog.Builder(owner).setTitle("未允許藍牙連線")
            .setMessage("要列出已配對的 OBD，請在應用程式權限中允許「附近裝置」。不啟用也能使用 GPS 行程。")
            .setPositiveButton("應用程式設定",(d,i)->open(owner,new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package",owner.getPackageName(),null))))
            .setNegativeButton("取消",null).show();
    }

    private static void open(Activity owner,Intent intent){
        try{owner.startActivity(intent);}
        catch(RuntimeException unavailable){
            Toast.makeText(owner,"請從車機的系統設定開啟",Toast.LENGTH_LONG).show();
        }
    }

    private static List<BluetoothDevice> paired(Context context) throws IOException {
        if(!allowed(context))throw new SecurityException();
        BluetoothManager manager=context.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
        if(adapter==null)throw new Unavailable("這台裝置未提供傳統藍牙");
        if(!adapter.isEnabled())throw new Unavailable("藍牙未開啟");
        List<BluetoothDevice> list=new ArrayList<>();
        for(BluetoothDevice device:adapter.getBondedDevices()){
            if(device.getType()!=BluetoothDevice.DEVICE_TYPE_LE)list.add(device);
        }
        return list;
    }

    static BluetoothDevice selected(Context context,String address) throws IOException {
        if(address.isEmpty())throw new Unavailable("請先選擇 OBD 裝置");
        for(BluetoothDevice device:paired(context)){
            if(address.equals(device.getAddress()))return device;
        }
        throw new Unavailable("原裝置已不在配對清單，請重新選擇");
    }

    static String summary(Context context,String address){
        if(address.isEmpty())return "選擇已配對的 OBD";
        String suffix=address.substring(Math.max(0,address.length()-5));
        try{return ObdChoices.label(selected(context,address).getName())+"  ·  "+suffix;}
        catch(IOException | RuntimeException unavailable){return "已選 OBD  ·  "+suffix;}
    }

    static void choose(Activity owner,String current,Consumer<String> accept){
        Map<String,String> names=new HashMap<>();
        String error=null;
        try{
            for(BluetoothDevice device:paired(owner))names.put(device.getAddress(),device.getName());
        }catch(SecurityException permission){
            denied(owner);
            return;
        }catch(IOException | RuntimeException unavailable){
            error=unavailable instanceof Unavailable?unavailable.getMessage():"無法讀取配對清單";
        }
        showChoices(owner,current,accept,new ObdChoices(names,current),error);
    }

    static void showChoices(Activity owner,String current,Consumer<String> accept,
                            ObdChoices choices,String error){
        AlertDialog.Builder dialog=new AlertDialog.Builder(owner)
            .setNegativeButton("取消",null)
            .setNeutralButton("藍牙設定",(d,i)->open(owner,new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        if(!current.isEmpty())dialog.setPositiveButton("清除選擇",(d,i)->accept.accept(""));
        if(error!=null || choices.labels.length==0){
            dialog.setTitle(error!=null?error:"沒有已配對的傳統藍牙裝置")
                .setMessage("請在系統藍牙設定配對傳統藍牙 ELM327，返回後再點選裝置。僅支援 BLE 的讀取器無法使用。");
        }else{
            dialog.setTitle("選擇已配對的 OBD · ELM327")
                .setSingleChoiceItems(choices.labels,choices.checked,(d,i)->{
                    d.dismiss();
                    accept.accept(choices.address(i));
                });
        }
        dialog.show();
    }
}
