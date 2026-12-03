package com.shabatlunar;

import android.content.*;

/** Reprograma tras reiniciar, actualizar o cambiar la hora del teléfono. */
public class ReinicioReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { Alarmas.programar(c); }
}
