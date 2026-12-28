package com.talkzone.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.*;

public class ChatsActivity extends AppCompatActivity {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final List<DocumentSnapshot> chats = new ArrayList<>();
    private final List<Map<String, String>> rows = new ArrayList<>();
    private String uid, myName;
    private SimpleAdapter adapter;
    private Button action;
    private EditText input;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) { finish(); return; }
        setContentView(R.layout.activity_chats);
        uid = FirebaseAuth.getInstance().getUid();
        action = findViewById(R.id.action);
        input = findViewById(R.id.name);
        ListView list = findViewById(R.id.list);
        adapter = new SimpleAdapter(this, rows, android.R.layout.simple_list_item_2,
                new String[]{"name", "last"}, new int[]{android.R.id.text1, android.R.id.text2});
        list.setAdapter(adapter);
        list.setOnItemClickListener((a, v, i, id) -> open(chats.get(i).getId(), rows.get(i).get("name")));
        action.setOnClickListener(v -> {
            String name = input.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (!name.matches("[a-z0-9_]{3,20}")) { toast(R.string.bad_name); return; }
            if (myName == null) claim(name); else startChat(name);
        });
        // التوكن يُحدَّث حتى ترى القواعد أن البريد تم التحقق منه
        FirebaseAuth.getInstance().getCurrentUser().getIdToken(true).addOnSuccessListener(t ->
            db.document("users/" + uid).addSnapshotListener(this, (doc, e) -> {
                if (e != null || doc == null) { toast(R.string.failed); return; }
                myName = doc.getString("username");
                action.setEnabled(true);
                action.setText(myName == null ? R.string.save : R.string.start);
                ((TextView) findViewById(R.id.me)).setText(myName == null ? "" : getString(R.string.my_name, myName));
            })).addOnFailureListener(e -> toast(R.string.failed));
        db.collection("chats").whereArrayContains("members", uid).addSnapshotListener(this, (snap, e) -> {
            if (e != null || snap == null) return;
            chats.clear();
            chats.addAll(snap.getDocuments());
            chats.sort((a, b) -> Long.compare(time(b), time(a)));
            rows.clear();
            for (DocumentSnapshot c : chats) {
                Map<String, String> row = new HashMap<>();
                for (Object member : (List<?>) c.get("members"))
                    if (!member.equals(uid)) row.put("name", c.getString("names." + member));
                row.put("last", c.getString("last"));
                rows.add(row);
            }
            adapter.notifyDataSetChanged();
        });
    }

    private long time(DocumentSnapshot c) {
        Date d = c.getDate("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
        return d == null ? 0 : d.getTime();
    }

    private void claim(String name) {
        DocumentReference ref = db.document("usernames/" + name);
        db.runTransaction(t -> {
            if (t.get(ref).exists()) return false;
            t.set(ref, Collections.singletonMap("uid", uid));
            t.set(db.document("users/" + uid), Collections.singletonMap("username", name));
            return true;
        }).addOnSuccessListener(ok -> { if (ok) input.setText(""); else toast(R.string.taken); })
          .addOnFailureListener(e -> toast(R.string.failed));
    }

    private void startChat(String name) {
        db.document("usernames/" + name).get().addOnSuccessListener(doc -> {
            String other = doc.getString("uid");
            if (other == null || other.equals(uid)) { toast(R.string.not_found); return; }
            List<String> members = new ArrayList<>(Arrays.asList(uid, other));
            Collections.sort(members);
            String id = members.get(0) + "_" + members.get(1);
            Map<String, Object> names = new HashMap<>();
            names.put(uid, myName);
            names.put(other, name);
            Map<String, Object> chat = new HashMap<>();
            chat.put("members", members);
            chat.put("names", names);
            db.document("chats/" + id).set(chat, SetOptions.merge())
              .addOnSuccessListener(x -> { input.setText(""); open(id, name); })
              .addOnFailureListener(e -> toast(R.string.failed));
        }).addOnFailureListener(e -> toast(R.string.failed));
    }

    private void open(String id, String name) {
        startActivity(new Intent(this, ChatActivity.class).putExtra("id", id).putExtra("name", name));
    }

    private void toast(int id) { Toast.makeText(this, id, Toast.LENGTH_LONG).show(); }
}
