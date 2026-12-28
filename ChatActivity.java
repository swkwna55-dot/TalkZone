package com.talkzone.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import java.util.*;
import android.text.format.DateFormat;

public class ChatActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String uid = FirebaseAuth.getInstance().getUid();
        String id = getIntent().getStringExtra("id");
        if (uid == null || id == null) { finish(); return; }
        setContentView(R.layout.activity_chat);
        ((TextView) findViewById(R.id.title)).setText("@" + getIntent().getStringExtra("name"));
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference chat = db.document("chats/" + id);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1);
        ((ListView) findViewById(R.id.list)).setAdapter(adapter);
        chat.collection("messages").orderBy("createdAt").limitToLast(200)
            .addSnapshotListener(this, MetadataChanges.INCLUDE, (snap, e) -> {
                if (e != null || snap == null) { Toast.makeText(this, R.string.failed, Toast.LENGTH_LONG).show(); return; }
                adapter.clear();
                for (DocumentSnapshot d : snap.getDocuments()) {
                    Date date = d.getDate("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
                    boolean mine = uid.equals(d.getString("sender"));
                    String who = mine ? "⬅ " : "➡ ";
                    String status = mine ? (d.getMetadata().hasPendingWrites() ? " 🕓" : " ✓") : "";
                    adapter.add(who + d.getString("text") + "\n" + DateFormat.getTimeFormat(this).format(date) + status);
                }
            });
        EditText input = findViewById(R.id.input);
        findViewById(R.id.send).setOnClickListener(v -> {
            String text = input.getText().toString().trim();
            if (text.isEmpty()) return;
            Map<String, Object> msg = new HashMap<>();
            msg.put("sender", uid);
            msg.put("text", text);
            msg.put("createdAt", FieldValue.serverTimestamp());
            WriteBatch batch = db.batch();
            batch.set(chat.collection("messages").document(), msg);
            batch.update(chat, "last", text, "updatedAt", FieldValue.serverTimestamp());
            batch.commit().addOnFailureListener(e -> Toast.makeText(this, R.string.failed, Toast.LENGTH_LONG).show());
            input.setText("");
        });
    }
}
