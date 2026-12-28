package id.tinydroid.suite;

import android.app.Service;
import android.content.*;
import android.os.*;
import java.util.Arrays;
import java.util.concurrent.*;

/** A service that says it wants a process of its own, as those of many apps do, and what somebody who binds to it sees. */
public class Layanan extends Service {
    static final LinkedBlockingQueue<String> log = new LinkedBlockingQueue<>();
    @Override public void onCreate() { log.add("create"); }
    @Override public int onStartCommand(Intent i, int f, int id) { log.add("start " + id); return START_NOT_STICKY; }
    @Override public IBinder onBind(Intent i) { log.add("bind " + i.getAction()); if (i.getAction().equals("nihil")) return null; Binder b = new Binder(); b.attachInterface(null, i.getAction()); return b; }
    @Override public boolean onUnbind(Intent i) { log.add("unbind " + i.getAction()); return i.getAction().equals("lagi"); }
    @Override public void onRebind(Intent i) { log.add("rebind " + i.getAction()); }
    @Override public void onDestroy() { log.add("destroy"); }

    public static class Kabar extends BroadcastReceiver { @Override public void onReceive(Context c, Intent i) { log.add("kabar " + i.getStringExtra("isi")); } }

    /** One client: what it hears goes into the same list, with its name in front. */
    static class Klien implements ServiceConnection {
        final String n; IBinder b; Klien(String n) { this.n = n; }
        @Override public void onServiceConnected(ComponentName c, IBinder x) { b = x; try { log.add(n + "+" + x.getInterfaceDescriptor()); } catch (RemoteException e) { } }
        @Override public void onServiceDisconnected(ComponentName c) { log.add(n + "-"); }
        @Override public void onNullBinding(ComponentName c) { log.add(n + "+null"); }
        Klien bind(Context c, String action, int flags) { Suite.eq(c.bindService(new Intent(c, Layanan.class).setAction(action), this, flags), true); return this; }
    }
    static void heard(String... w) throws Exception { for (String x : w) Suite.eq(log.poll(5, TimeUnit.SECONDS), x); Suite.eq(log.poll(30, TimeUnit.MILLISECONDS), null); }

    static void all(Suite s) {
        s.test("service of another process", () -> {
            final int auto = BIND_AUTO_CREATE;
            Suite.eq(s.startService(new Intent(s, Layanan.class)), new ComponentName(s, Layanan.class)); heard();
            // each kind of intent has its own answer, and is asked once
            Klien a = new Klien("a").bind(s, "satu", auto); heard("create", "bind satu", "a+satu");
            Klien b = new Klien("b").bind(s, "dua", auto); heard("bind dua", "b+dua");
            Klien c = new Klien("c").bind(s, "satu", auto); heard("c+satu"); Suite.eq(a.b == c.b, true); Suite.eq(a.b == b.b, false);
            Klien d = new Klien("d").bind(s, "nihil", auto); heard("bind nihil", "d+null"); s.unbindService(d); heard("unbind nihil");
            s.unbindService(a); heard(); s.unbindService(c); heard("unbind satu"); s.unbindService(b); heard("unbind dua", "destroy");
            // who does not want to start it waits until somebody else does
            a.bind(s, "satu", 0); heard(); b.bind(s, "satu", auto); heard("create", "bind satu", "a+satu", "b+satu"); s.unbindService(b); heard("a-", "a+null", "destroy"); s.unbindService(a); heard();
            // it lives on because it was started: the old answer still holds, and it hears of the next client if it wants to
            b.bind(s, "lagi", auto); heard("create", "bind lagi", "b+lagi"); s.startService(new Intent(s, Layanan.class)); heard("start 1"); s.unbindService(b); heard("unbind lagi"); a.bind(s, "lagi", auto); heard("a+lagi", "rebind lagi"); Suite.eq(a.b == b.b, true);
            Suite.eq(s.getSystemService(android.app.ActivityManager.class).getRunningServices(9).get(0).service, new ComponentName(s, Layanan.class)); s.unbindService(a); heard("unbind lagi"); Suite.eq(s.stopService(new Intent(s, Layanan.class)), true); heard("destroy"); Suite.eq(s.stopService(new Intent(s, Layanan.class)), false);
            // one that promises to show itself runs, whatever process it asks for
            s.startForegroundService(new Intent(s, Layanan.class)); heard("create", "start 1"); Suite.eq(s.stopService(new Intent(s, Layanan.class)), true); heard("destroy");
            s.sendBroadcast(new Intent(s, Kabar.class).putExtra("isi", "sampai")); heard("kabar sampai");
        });
    }
}
