package com.sajipandalam.worldtimeboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;

/** The app's one screen: the live board, the cities, the unit, and a button that places the widget. */
public class MainActivity extends Activity {
    private BoardView board;
    private LinearLayout places;
    private boolean loading;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(16), dp(16), dp(24));

        board = new BoardView(this);
        page.addView(board, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(400)));

        page.addView(button("Add to Home screen", new View.OnClickListener() {
            @Override public void onClick(View v) { pin(); }
        }), gap(dp(48), 16));

        places = new LinearLayout(this);
        places.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams under = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        under.topMargin = dp(8);
        page.addView(places, under);

        page.addView(turn("24-hour clock", !Store.twelve(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                Store.setTwelve(MainActivity.this, !on);
                show();
            }
        }), gap(dp(56), 8));
        page.addView(turn("Show \u00B0F", Store.fahrenheit(this), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                Store.setFahrenheit(MainActivity.this, on);
                show();
            }
        }), gap(dp(56), 8));

        TextView credit = text(13, R.color.soft, false);
        credit.setText("Weather data by Open-Meteo.com");
        credit.setGravity(Gravity.CENTER);
        credit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com/")));
                } catch (android.content.ActivityNotFoundException e) {
                    Log.w("WorldTimeBoard", "no browser", e);
                }
            }
        });
        page.addView(credit, gap(dp(48), 8));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        show();
        if (Store.isStale(this) || Store.lacksPlace(this)) load();
    }
    @Override protected void onPause() { super.onPause(); board.stop(); }

    private void show() {
        City[] cities = Store.cities(this);
        places.removeAllViews();
        for (int i = 0; i < cities.length; i++) places.addView(cityRow(cities[i], i, cities.length), gap(dp(68), 8));
        if (cities.length < Store.MOST) {
            final int next = cities.length;
            LinearLayout row = row();
            TextView add = text(17, R.color.accent, true);
            add.setText("Add a city");
            row.addView(add);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { choose(next); }
            });
            places.addView(row, gap(dp(56), 8));
        }
        board.redraw();
        BoardWidget.updateAll(getApplicationContext());
    }

    private LinearLayout cityRow(final City c, final int at, final int count) {
        LinearLayout row = row(), words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView name = text(17, R.color.ink, true);
        name.setText(c.name);
        oneLine(name);
        words.addView(name);
        if (!c.place.isEmpty()) {
            TextView place = text(13, R.color.soft, false);
            place.setText(c.place);
            oneLine(place);
            words.addView(place);
        }
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView edit = text(15, R.color.accent, true);
        edit.setText("Edit");
        edit.setPadding(dp(12), 0, 0, 0);
        row.addView(edit);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String[] all = {"Change city", "Rename", "Remove"};
                new AlertDialog.Builder(MainActivity.this).setTitle(c.name)
                    .setItems(count > 1 ? all : new String[] {all[0], all[1]}, new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int which) {
                            if (which == 0) choose(at);
                            else if (which == 1) rename(c, at);
                            else { Store.remove(MainActivity.this, at); show(); }
                        }
                    }).setNegativeButton("Cancel", null).show();
            }
        });
        return row;
    }

    private void rename(City c, final int at) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(12), dp(20), 0);
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(30)});
        input.setText(c.name);
        input.selectAll();
        box.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Rename").setView(box).setNegativeButton("Cancel", null)
            .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int which) {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) return;
                    Store.rename(MainActivity.this, at, name);
                    show();
                }
            }).create();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dialog.show();
        input.requestFocus();
    }

    private void load() {
        if (loading) return;
        loading = true;
        new Thread(new Runnable() {
            @Override public void run() {
                boolean done = true;
                try {
                    if (Store.isStale(getApplicationContext())) Store.refresh(getApplicationContext());
                } catch (Exception e) {
                    Log.w("WorldTimeBoard", "weather", e);
                    done = false;
                }
                try {
                    Store.findPlaces(getApplicationContext());
                } catch (Exception e) {
                    Log.w("WorldTimeBoard", "places", e); // the app then shows a city without its state, and looks again next time
                }
                final boolean ok = done;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        loading = false;
                        if (isDestroyed()) return;
                        if (ok) {
                            show();
                            if (Store.isStale(MainActivity.this)) load(); // a city changed meanwhile
                        } else {
                            toast("Could not load the weather. Check your internet connection.");
                        }
                    }
                });
            }
        }).start();
    }

    private void choose(final int at) {
        final ArrayAdapter<City> found = new ArrayAdapter<City>(this, android.R.layout.simple_list_item_2, android.R.id.text1, new ArrayList<City>()) {
            @Override public View getView(int i, View old, ViewGroup parent) {
                View v = super.getView(i, old, parent);
                ((TextView) v.findViewById(android.R.id.text1)).setText(getItem(i).name);
                ((TextView) v.findViewById(android.R.id.text2)).setText(getItem(i).place);
                return v;
            }
        };
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(12), dp(20), 0);
        final EditText input = new EditText(this);
        input.setHint("City name");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        box.addView(input);
        final TextView note = text(13, R.color.soft, false);
        note.setPadding(0, dp(8), 0, 0);
        box.addView(note);
        ListView list = new ListView(this);
        list.setAdapter(found);
        box.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260)));
        final AlertDialog dialog = new AlertDialog.Builder(this).setTitle(at < Store.cities(this).length ? "Change city" : "Add a city").setView(box).setNegativeButton("Cancel", null).create();

        final Runnable look = new Runnable() {
            @Override public void run() {
                final String words = input.getText().toString().trim();
                if (words.length() < 2) return;
                note.setText("Searching");
                new Thread(new Runnable() {
                    @Override public void run() {
                        List<City> got = null;
                        try {
                            got = Store.search(words);
                        } catch (Exception e) {
                            Log.w("WorldTimeBoard", "search", e);
                        }
                        final List<City> all = got;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (isDestroyed() || !words.equals(input.getText().toString().trim())) return; // an older search
                                found.clear();
                                if (all != null) found.addAll(all);
                                note.setText(all == null ? "Search failed. Check your internet connection." : all.isEmpty() ? "No city found. Try another spelling." : "");
                            }
                        });
                    }
                }).start();
            }
        };
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                input.removeCallbacks(look);
                input.postDelayed(look, 400);
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View v, int i, long id) {
                Store.setCity(MainActivity.this, at, found.getItem(i));
                dialog.dismiss();
                show();
                load();
            }
        });
        dialog.show();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        input.requestFocus();
    }

    /** Asks the launcher to place the widget. The call is newer than the SDK that this builds with, so it goes by name. */
    private void pin() {
        final String[] names = {"Small", "Medium", "Large"};
        new AlertDialog.Builder(this).setTitle("Which size?").setItems(names, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int which) { pin(BoardWidget.SIZES[which]); }
        }).setNegativeButton("Cancel", null).show();
    }

    private void pin(Class<?> size) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(this);
            if ((Boolean) AppWidgetManager.class.getMethod("isRequestPinAppWidgetSupported").invoke(m)
                && (Boolean) AppWidgetManager.class.getMethod("requestPinAppWidget", ComponentName.class, Bundle.class, PendingIntent.class)
                    .invoke(m, new ComponentName(this, size), null, null)) return;
        } catch (ReflectiveOperationException e) {
            Log.w("WorldTimeBoard", "pin", e);
        }
        toast("Hold an empty spot on the Home screen, choose Widgets, then World Time Board and a size.");
    }

    // ---- Parts ----

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private TextView text(int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setTextSize(size);
        t.setTextColor(getColor(color));
        t.setTypeface(bold ? Paper.BOLD : Paper.NORMAL);
        return t;
    }
    /** A setting that is on or off. A tap anywhere in its row turns it. */
    private LinearLayout turn(String words, boolean on, CompoundButton.OnCheckedChangeListener then) {
        LinearLayout row = row();
        TextView label = text(17, R.color.ink, true);
        label.setText(words);
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final Switch s = new Switch(this);
        s.setContentDescription(words);
        s.setChecked(on);
        s.setOnCheckedChangeListener(then);
        row.addView(s);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { s.toggle(); }
        });
        return row;
    }
    private static void oneLine(TextView t) {
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
    }
    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), 0, dp(16), 0);
        row.setBackgroundResource(R.drawable.box);
        return row;
    }
    private TextView button(String words, View.OnClickListener tap) {
        TextView b = text(17, R.color.on_accent, true);
        b.setText(words);
        b.setGravity(Gravity.CENTER);
        b.setBackgroundResource(R.drawable.button);
        b.setOnClickListener(tap);
        return b;
    }
    private LinearLayout.LayoutParams gap(int height, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, height);
        p.topMargin = dp(top);
        return p;
    }
}
