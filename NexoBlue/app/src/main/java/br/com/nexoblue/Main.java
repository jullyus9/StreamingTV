package br.com.nexoblue;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.view.View;
import android.widget.*;
import java.net.*;
import java.io.*;
import org.json.*;

public class Main extends Activity {
    private LinearLayout root;
    private SharedPreferences prefs;
    private String server, username, password;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("nexo", MODE_PRIVATE);
        server = prefs.getString("server", "");
        username = prefs.getString("user", "");
        password = prefs.getString("pass", "");
        if (!server.isEmpty() && !username.isEmpty() && !password.isEmpty()) connect();
        else login();
    }

    private void page() {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 28, 40, 36);
        root.setBackgroundColor(0xff080d18);
        scroll.addView(root);
        setContentView(scroll);
    }

    private void heading(String value) {
        TextView title = new TextView(this);
        title.setText(value);
        title.setTextColor(0xff399bff);
        title.setTextSize(30);
        title.setPadding(0, 0, 0, 18);
        root.addView(title);
    }

    private EditText field(String hint, String value, int type) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setInputType(type);
        input.setHint(hint);
        input.setHintTextColor(0xff91a3bd);
        input.setTextColor(Color.WHITE);
        input.setText(value);
        root.addView(input);
        return input;
    }

    private void login() {
        page();
        heading("NEXO BLUE");
        final EditText host = field("Servidor (https://...)", prefs.getString("server", ""), 17);
        final EditText user = field("Usuário", prefs.getString("user", ""), 1);
        final EditText pass = field("Senha", prefs.getString("pass", ""), 129);
        Button enter = button("CONECTAR");
        root.addView(enter);
        enter.setOnClickListener(v -> {
            server = host.getText().toString().trim().replaceAll("/+$", "");
            username = user.getText().toString().trim();
            password = pass.getText().toString();
            if (!(server.startsWith("https://") || server.startsWith("http://")) ||
                    username.isEmpty() || password.isEmpty()) {
                toast("Informe servidor, usuário e senha válidos.");
                return;
            }
            connect();
        });
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setFocusable(true);
        b.setTextSize(17);
        return b;
    }

    private void connect() {
        page();
        heading("NEXO BLUE");
        TextView status = text("Verificando acesso ao servidor...", 0xffdce8f7, 18);
        root.addView(status);
        new Thread(() -> {
            try {
                JSONObject response = request("");
                JSONObject info = response.optJSONObject("user_info");
                if (info == null || info.optInt("auth", 0) != 1) {
                    throw new IOException("O servidor não autorizou este acesso.");
                }
                prefs.edit().putString("server", server).putString("user", username)
                        .putString("pass", password).apply();
                runOnUiThread(this::home);
            } catch (Exception e) {
                runOnUiThread(() -> {
                    login();
                    toast("Não foi possível conectar: " + safeMessage(e));
                });
            }
        }).start();
    }

    private JSONObject request(String action) throws Exception {
        StringBuilder url = new StringBuilder(server)
                .append("/player_api.php?username=").append(URLEncoder.encode(username, "UTF-8"))
                .append("&password=").append(URLEncoder.encode(password, "UTF-8"));
        if (action != null && !action.isEmpty()) url.append("&action=").append(URLEncoder.encode(action, "UTF-8"));
        HttpURLConnection connection = (HttpURLConnection) new URL(url.toString()).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("Accept", "application/json");
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
        if (stream == null) throw new IOException("Resposta HTTP " + code);
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
            String line;
            while ((line = reader.readLine()) != null) body.append(line);
        } finally {
            connection.disconnect();
        }
        if (code < 200 || code >= 300) throw new IOException("Servidor respondeu HTTP " + code);
        return new JSONObject(body.toString());
    }

    private void home() {
        page();
        heading("NEXO BLUE");
        root.addView(text("Conectado. Escolha uma categoria:", 0xffdce8f7, 19));
        addSection("TV AO VIVO", "get_live_categories", "get_live_streams");
        addSection("FILMES", "get_vod_categories", "get_vod_streams");
        addSection("SÉRIES", "get_series_categories", "get_series");
        Button settings = button("ALTERAR SERVIDOR");
        root.addView(settings);
        settings.setOnClickListener(v -> login());
    }

    private void addSection(String label, String categoryAction, String itemAction) {
        Button section = button(label);
        root.addView(section);
        section.setOnClickListener(v -> loadCategories(label, categoryAction, itemAction));
    }

    private void loadCategories(String label, String action, String itemAction) {
        showLoading("Carregando " + label + "...");
        new Thread(() -> {
            try {
                JSONArray categories = requestArray(action);
                runOnUiThread(() -> {
                    page();
                    heading(label);
                    if (categories.length() == 0) root.addView(text("Nenhuma categoria retornada pelo servidor.", 0xffdce8f7, 17));
                    for (int i = 0; i < categories.length(); i++) {
                        JSONObject category = categories.optJSONObject(i);
                        if (category == null) continue;
                        String id = category.optString("category_id", "");
                        String name = category.optString("category_name", "Categoria");
                        Button b = button(name);
                        root.addView(b);
                        b.setOnClickListener(v -> loadItems(name, id, itemAction));
                    }
                    Button back = button("VOLTAR");
                    root.addView(back);
                    back.setOnClickListener(v -> home());
                });
            } catch (Exception e) {
                runOnUiThread(() -> { home(); toast("Erro ao carregar categorias: " + safeMessage(e)); });
            }
        }).start();
    }

    private JSONArray requestArray(String action) throws Exception {
        StringBuilder url = new StringBuilder(server)
                .append("/player_api.php?username=").append(URLEncoder.encode(username, "UTF-8"))
                .append("&password=").append(URLEncoder.encode(password, "UTF-8"))
                .append("&action=").append(URLEncoder.encode(action, "UTF-8"));
        HttpURLConnection c = (HttpURLConnection) new URL(url.toString()).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        int code = c.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        if (in == null) throw new IOException("Resposta HTTP " + code);
        StringBuilder body = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) body.append(line);
        } finally { c.disconnect(); }
        if (code < 200 || code >= 300) throw new IOException("Servidor respondeu HTTP " + code);
        return new JSONArray(body.toString());
    }

    private void loadItems(String categoryName, String categoryId, String action) {
        showLoading("Carregando " + categoryName + "...");
        new Thread(() -> {
            try {
                String query = action + "&category_id=" + URLEncoder.encode(categoryId, "UTF-8");
                JSONArray items = requestArrayWithCategory(action, categoryId);
                runOnUiThread(() -> {
                    page();
                    heading(categoryName);
                    if (items.length() == 0) root.addView(text("Nenhum conteúdo nesta categoria.", 0xffdce8f7, 17));
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject item = items.optJSONObject(i);
                        if (item == null) continue;
                        String name = item.optString("name", "Conteúdo");
                        root.addView(text(name, Color.WHITE, 18));
                    }
                    Button back = button("VOLTAR ÀS CATEGORIAS");
                    root.addView(back);
                    back.setOnClickListener(v -> home());
                });
            } catch (Exception e) {
                runOnUiThread(() -> { home(); toast("Erro ao carregar conteúdo: " + safeMessage(e)); });
            }
        }).start();
    }

    private JSONArray requestArrayWithCategory(String action, String categoryId) throws Exception {
        String url = server + "/player_api.php?username=" + URLEncoder.encode(username, "UTF-8")
                + "&password=" + URLEncoder.encode(password, "UTF-8")
                + "&action=" + URLEncoder.encode(action, "UTF-8")
                + "&category_id=" + URLEncoder.encode(categoryId, "UTF-8");
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(25000);
        int code = c.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
        if (in == null) throw new IOException("Resposta HTTP " + code);
        StringBuilder body = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            String line;
            while ((line = r.readLine()) != null) body.append(line);
        } finally { c.disconnect(); }
        if (code < 200 || code >= 300) throw new IOException("Servidor respondeu HTTP " + code);
        return new JSONArray(body.toString());
    }

    private void showLoading(String message) {
        page();
        heading("NEXO BLUE");
        root.addView(text(message, 0xffdce8f7, 18));
    }

    private TextView text(String value, int color, int size) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setPadding(0, 10, 0, 10);
        return t;
    }

    private String safeMessage(Exception e) {
        String m = e.getMessage();
        return m == null || m.trim().isEmpty() ? "verifique o endereço e os dados de acesso" : m;
    }

    private void toast(String value) {
        Toast.makeText(this, value, Toast.LENGTH_LONG).show();
    }

    @Override public void onBackPressed() {
        home();
    }
}
