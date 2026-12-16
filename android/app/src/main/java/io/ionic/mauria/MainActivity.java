package io.ionic.mauria;

import android.os.Bundle;

import com.getcapacitor.BridgeActivity;

import io.ionic.mauria.widget.MauriaWidgetPlugin;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(MauriaWidgetPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
