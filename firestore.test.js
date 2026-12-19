const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
}

function validProfile(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    userId: uid,
    displayName: "Minh HTZK",
    handle: "minhhtzk",
    bio: "Xây dựng cộng đồng HTZK Team",
    role: "Creator",
    coverKey: "hero",
    visibility: "public",
    followerCount: 0,
    followingCount: 0,
    postCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validPost(uid, overrides = {}) {
  const ts = pastDate(10000);
  return {
    authorId: uid,
    authorName: "Minh HTZK",
    authorHandle: "minhhtzk",
    authorRole: "Creator",
    content: "Chào mừng anh em gia nhập mạng xã hội HTZK Team! #HTZKTeam",
    category: "Nổi bật",
    coverKey: "spotlight",
    tags: ["HTZKTeam"],
    visibility: "public",
    likeCount: 0,
    commentCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any HTZK Team data", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("posts").where("visibility", "==", "public").get());
  await assertFails(db.collection("profiles").where("visibility", "==", "public").get());
  await assertFails(db.collection("posts").doc("p1").set(validPost(ALICE_UID)));
  await assertFails(db.collection("users").doc(ALICE_UID).get());
});

test("Private users collection enforces strict PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ email: "hack@example.com", updatedAt: pastDate(500) }));
  await assertFails(bobDb.collection("users").get());
});

test("Public profiles: valid create, owner edit, and atomic follow/unfollow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("profiles").doc(ALICE_UID).set(validProfile(ALICE_UID)));
  await assertSucceeds(
    bobDb.collection("profiles").doc(BOB_UID).set(validProfile(BOB_UID, { displayName: "Lan HTZK", handle: "lanhtzk" }))
  );

  // Filtered public list succeeds; unfiltered list fails
  await assertSucceeds(aliceDb.collection("profiles").where("visibility", "==", "public").get());
  await assertFails(aliceDb.collection("profiles").get());

  // Shadow update with ghost field fails
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({ isAdmin: true, updatedAt: pastDate(500) })
  );

  // Cross-user direct followerCount bump without following doc fails
  await assertFails(
    bobDb.collection("profiles").doc(ALICE_UID).update({ followerCount: 1, updatedAt: pastDate(500) })
  );

  // Atomic batch follow succeeds
  const batch = bobDb.batch();
  const followRef = bobDb.collection("users").doc(BOB_UID).collection("following").doc(ALICE_UID);
  const aliceProfileRef = bobDb.collection("profiles").doc(ALICE_UID);
  batch.set(followRef, {
    userId: BOB_UID,
    targetUserId: ALICE_UID,
    targetName: "Minh HTZK",
    targetHandle: "minhhtzk",
    createdAt: pastDate(500),
  });
  batch.update(aliceProfileRef, { followerCount: 1, updatedAt: pastDate(500) });
  await assertSucceeds(batch.commit());
});

test("Posts: valid create, filtered list, edit, reject ghost id field and future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("posts").doc("post_1").set(validPost(ALICE_UID)));
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "public").get());
  await assertFails(bobDb.collection("posts").get());

  // Reject @DocumentId 'id' inside written payload
  await assertFails(aliceDb.collection("posts").doc("post_2").set(validPost(ALICE_UID, { id: "post_2" })));

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("posts").doc("post_3").set(validPost(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Author can edit content; other user cannot
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").update({
      content: "Nội dung đã cập nhật cho HTZK Team!",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({
      content: "Hijacked!",
      updatedAt: pastDate(500),
    })
  );
});

test("Atomic like/unlike and comments obey security rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertSucceeds(aliceDb.collection("posts").doc("post_1").set(validPost(ALICE_UID)));

  // Non-atomic likeCount bump fails
  await assertFails(bobDb.collection("posts").doc("post_1").update({ likeCount: 1, updatedAt: pastDate(500) }));

  // Atomic batch like succeeds
  const likeBatch = bobDb.batch();
  likeBatch.set(bobDb.collection("posts").doc("post_1").collection("likes").doc(BOB_UID), {
    userId: BOB_UID,
    postId: "post_1",
    createdAt: pastDate(500),
  });
  likeBatch.set(bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post_1"), {
    userId: BOB_UID,
    postId: "post_1",
    createdAt: pastDate(500),
  });
  likeBatch.update(bobDb.collection("posts").doc("post_1"), {
    likeCount: 1,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(likeBatch.commit());

  // Comment create & filtered list
  const ts = pastDate(500);
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").collection("comments").doc("c1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Lan HTZK",
      authorHandle: "lanhtzk",
      authorRole: "Designer",
      text: "Đỉnh quá team ơi!",
      visibility: "public",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_1").collection("comments").where("visibility", "==", "public").get()
  );
  await assertFails(aliceDb.collection("posts").doc("post_1").collection("comments").get());
  await assertFails(aliceDb.collection("posts").doc("post_1").collection("comments").doc("c1").delete());
  await assertSucceeds(bobDb.collection("posts").doc("post_1").collection("comments").doc("c1").delete());
});

test("Notifications and bookmarks enforce ownership and actor integrity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Bob can notify Alice with actorId == bob
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      actorId: BOB_UID,
      actorName: "Lan HTZK",
      type: "like",
      message: "đã thích bài viết của bạn",
      targetPostId: "post_1",
      read: false,
      createdAt: pastDate(500),
    })
  );
  // Spoofed actorId fails
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n2").set({
      actorId: ALICE_UID,
      actorName: "Spoof",
      type: "like",
      message: "fake",
      read: false,
      createdAt: pastDate(500),
    })
  );
  // Bob cannot read Alice's notifications
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  // Alice can read and mark read
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").update({ read: true })
  );
  // Bookmarks isolated
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("post_1").set({
      userId: ALICE_UID,
      postId: "post_1",
      createdAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
});

test("Brand-new user onboarding: reading non-existent profile/post succeeds before create", async () => {
  const newUid = "brand_new_user_789";
  const newDb = testEnv.authenticatedContext(newUid).firestore();
  const ts = pastDate(500);

  // Reading non-existent docs during cold-start / ensureUserInitialized must NOT trigger PERMISSION_DENIED
  await assertSucceeds(newDb.collection("users").doc(newUid).get());
  await assertSucceeds(newDb.collection("profiles").doc(newUid).get());
  await assertSucceeds(newDb.collection("posts").doc("does_not_exist").get());
  await assertSucceeds(
    newDb.collection("posts").doc("does_not_exist").collection("comments").doc("c0").get()
  );

  // Cross-user private doc get must still fail even when non-existent
  const otherDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(otherDb.collection("users").doc(newUid).get());

  // Full onboarding sequence matching SocialRepository.ensureUserInitialized
  await assertSucceeds(
    newDb.collection("users").doc(newUid).set({
      userId: newUid,
      email: "newuser@example.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(newDb.collection("profiles").doc(newUid).set(validProfile(newUid)));
  await assertSucceeds(
    newDb.collection("users").doc(newUid).collection("notifications").doc("welcome_htzk").set({
      actorId: newUid,
      actorName: "HTZK Team",
      type: "welcome",
      message: "Chào mừng bạn gia nhập HTZK Team!",
      read: false,
      createdAt: ts,
    })
  );

  // First post batch create + profile postCount increment
  const batch = newDb.batch();
  batch.set(newDb.collection("posts").doc("first_post"), validPost(newUid));
  batch.update(newDb.collection("profiles").doc(newUid), { postCount: 1, updatedAt: pastDate(200) });
  await assertSucceeds(batch.commit());
});

test("Extended Facebook-style profile fields obey validation rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(aliceDb.collection("profiles").doc(ALICE_UID).set(validProfile(ALICE_UID)));

  await assertSucceeds(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      bio: "Làm thiết kế & công nghệ tại HTZK Team.",
      workplace: "HTZK Studio",
      education: "Đại học Bách Khoa",
      currentCity: "TP. Hồ Chí Minh",
      hometown: "Đà Nẵng",
      relationship: "Độc thân",
      website: "https://htzk.team",
      socialLinks: "github.com/htzk",
      birthday: "15/08/2001",
      phone: "0901234567",
      featuredNote: "Đang xây dựng tính năng mới!",
      hobbies: ["Thiết kế", "Lập trình", "Cà phê"],
      avatarData: "iVBORw0KGgoAAAANSUhEUg==",
      coverData: "iVBORw0KGgoAAAANSUhEUg==",
      updatedAt: pastDate(300),
    })
  );

  // Reject invalid relationship enum
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      relationship: "INVALID_STATUS",
      updatedAt: pastDate(200),
    })
  );

  // Reject non-https website
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      website: "http://insecure.example.com",
      updatedAt: pastDate(200),
    })
  );

  // Reject oversized avatarData (> 160k chars)
  await assertFails(
    aliceDb.collection("profiles").doc(ALICE_UID).update({
      avatarData: "A".repeat(160001),
      updatedAt: pastDate(200),
    })
  );
});

test("Conversations & messages enforce participant isolation and attachment limits", async () => {
  const charlieUid = "charlie_999";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(charlieUid).firestore();
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const participants = [ALICE_UID, BOB_UID];
  const ts = pastDate(500);

  // Non-existent get succeeds for signed-in user before creating conversation
  await assertSucceeds(aliceDb.collection("conversations").doc(convId).get());

  // Alice creates conversation with Bob
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).set({
      participantIds: participants,
      memberAId: ALICE_UID,
      memberAName: "Minh HTZK",
      memberAHandle: "minhhtzk",
      memberBId: BOB_UID,
      memberBName: "Lan HTZK",
      memberBHandle: "lanhtzk",
      lastMessageText: "Chào Lan!",
      lastMessageType: "text",
      lastSenderId: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Both participants can list their conversations
  await assertSucceeds(
    aliceDb.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get()
  );

  // Outsider Charlie cannot read or list Alice/Bob conversation
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(
    charlieDb.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get()
  );

  // Messages: text, image, file, call
  const msgCol = aliceDb.collection("conversations").doc(convId).collection("messages");
  await assertSucceeds(
    msgCol.doc("m_text").set({
      conversationId: convId,
      participantIds: participants,
      senderId: ALICE_UID,
      senderName: "Minh HTZK",
      type: "text",
      text: "Chào Lan!",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    msgCol.doc("m_img").set({
      conversationId: convId,
      participantIds: participants,
      senderId: ALICE_UID,
      senderName: "Minh HTZK",
      type: "image",
      text: "Đã gửi một hình ảnh",
      attachmentName: "photo.jpg",
      attachmentSize: "24.1 KB",
      attachmentMime: "image/jpeg",
      attachmentData: "aGVsbG8=",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    msgCol.doc("m_file").set({
      conversationId: convId,
      participantIds: participants,
      senderId: ALICE_UID,
      senderName: "Minh HTZK",
      type: "file",
      text: "Đã gửi tệp: notes.txt",
      attachmentName: "notes.txt",
      attachmentSize: "1.2 KB",
      attachmentMime: "text/plain",
      attachmentData: "bm90ZXM=",
      createdAt: ts,
    })
  );

  // Spoofed senderId fails
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_spoof").set({
      conversationId: convId,
      participantIds: participants,
      senderId: ALICE_UID,
      senderName: "Spoof",
      type: "text",
      text: "fake",
      createdAt: ts,
    })
  );

  // Outsider Charlie cannot list or send messages
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages")
      .where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("m_out").set({
      conversationId: convId,
      participantIds: participants,
      senderId: charlieUid,
      senderName: "Charlie",
      type: "text",
      text: "intrude",
      createdAt: ts,
    })
  );

  // Only sender can delete their message
  await assertFails(bobDb.collection("conversations").doc(convId).collection("messages").doc("m_text").delete());
  await assertSucceeds(msgCol.doc("m_text").delete());

  // Message & call notification types allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_msg").set({
      actorId: ALICE_UID,
      actorName: "Minh HTZK",
      type: "message",
      message: "đã nhắn tin cho bạn",
      read: false,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).collection("notifications").doc("n_call").set({
      actorId: ALICE_UID,
      actorName: "Minh HTZK",
      type: "call",
      message: "đã gọi cho bạn",
      read: false,
      createdAt: ts,
    })
  );
});

test("Voice & video call signaling enforces participant rules", async () => {
  const charlieUid = "charlie_999";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(charlieUid).firestore();
  const convId = `${ALICE_UID}_${BOB_UID}`;
  const participants = [ALICE_UID, BOB_UID];
  const ts = pastDate(500);

  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      conversationId: convId,
      participantIds: participants,
      callerId: ALICE_UID,
      callerName: "Minh HTZK",
      calleeId: BOB_UID,
      calleeName: "Lan HTZK",
      callType: "video",
      status: "ringing",
      durationSeconds: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice sends WebRTC SDP offer
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      offerSdp: "v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n",
      updatedAt: pastDate(300),
    })
  );

  // Bob accepts and sends WebRTC SDP answer
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").update({
      status: "accepted",
      answerSdp: "v=0\r\no=- 456 2 IN IP4 127.0.0.1\r\n",
      durationSeconds: 0,
      updatedAt: pastDate(200),
    })
  );

  // Participants exchange ICE candidates
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("candidates").doc("c_a1").set({
      callId: "call_1",
      participantIds: participants,
      senderId: ALICE_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      sdp: "candidate:1 1 udp 2122260223 192.168.1.2 50000 typ host",
      createdAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_1").collection("candidates")
      .where("participantIds", "array-contains", BOB_UID).get()
  );

  // Spoofed ICE candidate sender fails
  await assertFails(
    bobDb.collection("calls").doc("call_1").collection("candidates").doc("c_spoof").set({
      callId: "call_1",
      participantIds: participants,
      senderId: ALICE_UID,
      sdpMid: "0",
      sdpMLineIndex: 0,
      sdp: "candidate:fake",
      createdAt: ts,
    })
  );

  // Charlie cannot read call or ICE candidates
  await assertFails(charlieDb.collection("calls").doc("call_1").get());
  await assertFails(
    charlieDb.collection("calls").doc("call_1").collection("candidates")
      .where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    charlieDb.collection("calls").doc("call_1").update({
      status: "ended",
      durationSeconds: 10,
      updatedAt: pastDate(100),
    })
  );

  // Alice ends call with duration
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").update({
      status: "ended",
      durationSeconds: 42,
      updatedAt: pastDate(50),
    })
  );
});

