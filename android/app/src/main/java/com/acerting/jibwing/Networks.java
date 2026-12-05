package com.acerting.jibwing;

import android.content.Context;
import android.net.*;
import android.net.wifi.WifiNetworkSpecifier;
import android.net.wifi.WifiManager;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Socket-specific routes: camera Wi-Fi never becomes the process-wide Internet route. */
final class Networks implements AutoCloseable {
    private final ConnectivityManager manager;
    private final WifiManager wifiManager;
    private final List<ConnectivityManager.NetworkCallback> callbacks=new ArrayList<>();
    private volatile Exception failure;
    private volatile boolean closing;
    private final Context context;
    Networks(Context context){this.context=context;manager=context.getSystemService(ConnectivityManager.class);wifiManager=context.getSystemService(WifiManager.class);}
    void check(){if(failure!=null)throw new IllegalStateException(failure.getMessage(),failure);}
    Network internet(boolean cellular,boolean cameraWifi) throws Exception {
        if(cellular)return request(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),20000,context.getString(R.string.cellular_unavailable));
        Network network=manager.getActiveNetwork();NetworkCapabilities capabilities=manager.getNetworkCapabilities(network);
        if(network==null||capabilities==null||!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            throw new IllegalStateException(context.getString(R.string.no_internet));
        if(cameraWifi&&capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)&&!wifiManager.isStaConcurrencyForLocalOnlyConnectionsSupported())
            throw new IllegalStateException(context.getString(R.string.wifi_concurrency));
        return network;
    }
    Network camera(String ssid,String password) throws Exception {
        WifiNetworkSpecifier specifier=new WifiNetworkSpecifier.Builder().setSsid(ssid).setWpa2Passphrase(password).build();
        return request(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).setNetworkSpecifier(specifier).build(),45000,
            context.getString(R.string.camera_wifi_unavailable));
    }
    private Network request(NetworkRequest request,int timeout,String error) throws Exception {
        CompletableFuture<Network> future=new CompletableFuture<>();
        ConnectivityManager.NetworkCallback callback=new ConnectivityManager.NetworkCallback(){
            @Override public void onAvailable(Network network){future.complete(network);}
            @Override public void onUnavailable(){future.completeExceptionally(new IllegalStateException(error));}
            @Override public void onLost(Network network){if(!closing)failure=new IllegalStateException("A required phone network disconnected");}
        };
        callbacks.add(callback);manager.requestNetwork(request,callback,timeout);
        return future.get(timeout+1000L,TimeUnit.MILLISECONDS);
    }
    @Override public void close(){closing=true;for(ConnectivityManager.NetworkCallback callback:callbacks)manager.unregisterNetworkCallback(callback);callbacks.clear();}
}
