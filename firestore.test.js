const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CUSTOMER_UID = "customer_alice_123";
const OTHER_UID = "customer_bob_456";
const ADMIN_UID = "studio_admin_999";
const ADMIN_EMAIL = "studiopixy64@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validServicePayload(now = new Date(Date.now() - 2000)) {
  return {
    name: "8x10 Photo Frame",
    nameHindi: "8x10 फोटो फ्रेम",
    category: "PHOTO_FRAMES",
    priceInr: 450,
    unitLabel: "per frame",
    description: "Matte gold and obsidian wooden frame with clear glass.",
    imageKey: "drawable:img_frames_showcase",
    popular: true,
    active: true,
    sortOrder: 3,
    createdAt: now,
    updatedAt: now,
  };
}

function validBusinessConfigPayload(now = new Date(Date.now() - 2000)) {
  return {
    businessName: "Studio Pixy",
    tagline: "Capturing Timeless Moments",
    whatsappNumber: "+919876543210",
    phoneNumber: "+919876543210",
    address: "Shop 12, Main Market Road, New Delhi",
    email: "studiopixy64@gmail.com",
    openingHours: "Mon-Sat 9:30 AM - 8:30 PM",
    googleMapsQuery: "Studio Pixy Photography Studio",
    offerBadge: "FESTIVE 15% OFF",
    offerDescription: "15% off on 16x20 Gold Frames & Wedding Albums.",
    aboutDescription: "Studio Pixy is a modern photography and fine printing studio.",
    createdAt: now,
    updatedAt: now,
  };
}

function validOrderPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    customerEmail: "alice@example.com",
    customerName: "Aarav Sharma",
    customerPhone: "+919811122233",
    deliveryDetails: "Home Delivery - Sector 14, New Delhi",
    requirements: "Need urgent pickup by 5 PM",
    items: [
      {
        serviceId: "svc_passport",
        serviceName: "Urgent Passport Photo",
        unitPriceInr: 150,
        quantity: 2,
        lineTotalInr: 300,
      },
    ],
    totalQuantity: 2,
    totalAmountInr: 300,
    status: "PENDING",
    adminNotes: "",
    createdAt: now,
    updatedAt: now,
  };
}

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("services").get());
  await assertFails(unauthDb.collection("business_config").doc("studio_profile").get());
  await assertFails(unauthDb.collection("orders").where("userId", "==", CUSTOMER_UID).get());
  await assertFails(unauthDb.collection("reviews").get());
  await assertFails(unauthDb.collection("users").doc(CUSTOMER_UID).get());
});

test("Services catalog: customers can read, only verified admin can mutate", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const spoofedAdminDb = testEnv
    .authenticatedContext(OTHER_UID, { email: ADMIN_EMAIL, email_verified: false })
    .firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  // Admin creates service (no `id` field inside body)
  await assertSucceeds(
    adminDb.collection("services").doc("frame_8x10").set(validServicePayload())
  );

  // Spoofed unverified email rejected
  await assertFails(
    spoofedAdminDb.collection("services").doc("frame_spoof").set(validServicePayload())
  );

  // Customer cannot create/update/delete services
  await assertFails(
    customerDb.collection("services").doc("frame_cust").set(validServicePayload())
  );
  await assertFails(
    customerDb.collection("services").doc("frame_8x10").update({ priceInr: 1 })
  );

  // Customer can read/list services
  await assertSucceeds(customerDb.collection("services").get());

  // Admin can update price while preserving createdAt
  await assertSucceeds(
    adminDb.collection("services").doc("frame_8x10").update({
      priceInr: 550,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    adminDb.collection("services").doc("frame_8x10").update({
      priceInr: 600,
      ghostField: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can create, update (including availableSizes & uploaded data URL imageKey), and delete MUG_PRINTING products
  await assertSucceeds(
    adminDb.collection("services").doc("mug_magic_test").set({
      ...validServicePayload(),
      name: "Magic Heat Photo Mug",
      nameHindi: "मैजिक फोटो मग",
      category: "MUG_PRINTING",
      priceInr: 449,
      unitLabel: "per mug",
      availableSizes: "11 oz Classic, 15 oz Large",
      imageKey: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    })
  );
  await assertSucceeds(
    adminDb.collection("services").doc("mug_magic_test").update({
      priceInr: 499,
      availableSizes: "11 oz Classic, 15 oz Large, Heart Handle",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    customerDb.collection("services").doc("mug_cust_bad").set({
      ...validServicePayload(),
      category: "MUG_PRINTING",
      availableSizes: "11 oz",
    })
  );
  await assertFails(
    adminDb.collection("services").doc("mug_invalid_cat").set({
      ...validServicePayload(),
      category: "INVALID_CATEGORY",
    })
  );
  await assertSucceeds(customerDb.collection("services").doc("mug_magic_test").get());
  await assertSucceeds(adminDb.collection("services").doc("mug_magic_test").delete());
});

test("Business config: customer reads studio_profile, admin updates contact info", async () => {
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const customerDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();

  await assertSucceeds(
    adminDb.collection("business_config").doc("studio_profile").set(validBusinessConfigPayload())
  );

  await assertSucceeds(customerDb.collection("business_config").doc("studio_profile").get());
  await assertFails(customerDb.collection("business_config").get());
  await assertFails(
    customerDb.collection("business_config").doc("studio_profile").update({
      whatsappNumber: "+910000000000",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    adminDb.collection("business_config").doc("studio_profile").update({
      whatsappNumber: "+919999888877",
      openingHours: "Daily 9 AM - 9 PM",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Orders: owner isolation, filtered list query, and admin status transitions", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Customer creates own order starting as PENDING
  await assertSucceeds(
    aliceDb.collection("orders").doc("order_1").set(validOrderPayload(CUSTOMER_UID))
  );

  // Reject spoofing another userId or pre-confirming status
  await assertFails(
    aliceDb.collection("orders").doc("order_bad_uid").set(validOrderPayload(OTHER_UID))
  );
  await assertFails(
    aliceDb.collection("orders").doc("order_bad_status").set({
      ...validOrderPayload(CUSTOMER_UID),
      status: "COMPLETED",
    })
  );

  // Filtered query succeeds; unfiltered customer list query fails; Bob cannot read Alice's order
  await assertSucceeds(
    aliceDb.collection("orders").where("userId", "==", CUSTOMER_UID).get()
  );
  await assertFails(aliceDb.collection("orders").get());
  await assertFails(bobDb.collection("orders").doc("order_1").get());
  await assertFails(
    aliceDb.collection("orders").doc("order_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can list all orders and transition through all 6 statuses
  await assertSucceeds(adminDb.collection("orders").get());
  for (const nextStatus of [
    "CONFIRMED",
    "PROCESSING",
    "READY_FOR_DELIVERY",
    "COMPLETED",
    "CANCELLED",
    "PENDING",
  ]) {
    await assertSucceeds(
      adminDb.collection("orders").doc("order_1").update({
        status: nextStatus,
        adminNotes: `Moved to ${nextStatus}`,
        updatedAt: new Date(Date.now() - 500),
      })
    );
  }

  // Reject invalid status value even from Admin
  await assertFails(
    adminDb.collection("orders").doc("order_1").update({
      status: "SHIPPED_UNKNOWN",
      adminNotes: "Invalid",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Legacy order created before deliveryDetails field existed can still be updated by Admin
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const legacy = validOrderPayload(CUSTOMER_UID);
    delete legacy.deliveryDetails;
    await context.firestore().collection("orders").doc("legacy_order").set(legacy);
  });
  await assertSucceeds(
    adminDb.collection("orders").doc("legacy_order").update({
      status: "READY_FOR_DELIVERY",
      adminNotes: "Ready at counter",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Users PII & Reviews & Admins lock", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice",
      email: "alice@example.com",
      phone: "+919811122233",
      notes: "",
      orderCount: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read Alice PII or list /users
  await assertFails(bobDb.collection("users").doc(CUSTOMER_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Admin can list and view customer profiles
  await assertSucceeds(adminDb.collection("users").get());

  // Self-promotion to /admins rejected
  await assertFails(
    aliceDb.collection("admins").doc(CUSTOMER_UID).set({ email: "alice@example.com" })
  );

  // Reviews: Alice posts review, Bob reads it, Bob cannot delete Alice's review
  await assertSucceeds(
    aliceDb.collection("reviews").doc("rev_1").set({
      userId: CUSTOMER_UID,
      authorName: "Alice",
      rating: 5,
      serviceUsed: "Wedding Photography",
      comment: "Amazing gold frame quality and fast delivery!",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("reviews").get());
  await assertFails(bobDb.collection("reviews").doc("rev_1").delete());
});

function validPaymentPayload(uid, orderId, now = new Date(Date.now() - 2000)) {
  return {
    orderId,
    userId: uid,
    customerName: "Aarav Sharma",
    customerPhone: "+919811122233",
    receiptNumber: "PIXY-RCPT-101",
    stage: "ADVANCE",
    method: "UPI_QR",
    status: "PENDING",
    amountInr: 300,
    orderTotalInr: 1000,
    advancePercentage: 30,
    upiApp: "",
    upiReference: "",
    screenshotUrl: "",
    verifiedByAdmin: false,
    adminNotes: "",
    createdAt: now,
    updatedAt: now,
  };
}

test("Payments: zero-trust rules prevent self-verification and isolate user records", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  // Order created with advance fields must start PENDING and paidAmountInr == 0
  await assertSucceeds(
    aliceDb.collection("orders").doc("order_pay_1").set({
      ...validOrderPayload(CUSTOMER_UID),
      totalAmountInr: 1000,
      advancePercentage: 30,
      advanceAmountInr: 300,
      paidAmountInr: 0,
      paymentMethod: "UPI_QR",
      paymentStatus: "PENDING",
    })
  );

  // Reject customer trying to create an already-paid order
  await assertFails(
    aliceDb.collection("orders").doc("order_pay_cheated").set({
      ...validOrderPayload(CUSTOMER_UID),
      totalAmountInr: 1000,
      advancePercentage: 30,
      advanceAmountInr: 300,
      paidAmountInr: 300,
      paymentMethod: "UPI_QR",
      paymentStatus: "ADVANCE_PAID",
    })
  );

  // Customer creates PENDING payment linked to own order
  await assertSucceeds(
    aliceDb
      .collection("payments")
      .doc("pay_1")
      .set(validPaymentPayload(CUSTOMER_UID, "order_pay_1"))
  );

  // Reject payment pre-marked ADVANCE_PAID or verifiedByAdmin=true
  await assertFails(
    aliceDb.collection("payments").doc("pay_bad_status").set({
      ...validPaymentPayload(CUSTOMER_UID, "order_pay_1"),
      status: "ADVANCE_PAID",
    })
  );
  await assertFails(
    aliceDb.collection("payments").doc("pay_bad_admin").set({
      ...validPaymentPayload(CUSTOMER_UID, "order_pay_1"),
      verifiedByAdmin: true,
    })
  );

  // Reject Bob creating payment on Alice's order or reading Alice's payment
  await assertFails(
    bobDb
      .collection("payments")
      .doc("pay_bob_hijack")
      .set(validPaymentPayload(OTHER_UID, "order_pay_1"))
  );
  await assertFails(bobDb.collection("payments").doc("pay_1").get());

  // Alice can attach UPI Transaction ID and payment screenshot while remaining PENDING
  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_1").update({
      upiApp: "PhonePe",
      upiReference: "UTR412345678901",
      screenshotUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Alice CANNOT mark her own UPI payment ADVANCE_PAID, FULLY_PAID, or FAILED
  await assertFails(
    aliceDb.collection("payments").doc("pay_1").update({
      status: "ADVANCE_PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("payments").doc("pay_1").update({
      verifiedByAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can verify payment and sync order payment totals across statuses
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_1").update({
      status: "ADVANCE_PAID",
      verifiedByAdmin: true,
      adminNotes: "Screenshot & UTR verified on PhonePe",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("orders").doc("order_pay_1").update({
      paidAmountInr: 300,
      paymentStatus: "ADVANCE_PAID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    adminDb.collection("payments").doc("pay_1").update({
      status: "REFUNDED",
      adminNotes: "Refunded to customer",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Admin can update advance percentage, UPI ID & uploaded UPI QR image in business_config
  await assertSucceeds(
    adminDb.collection("business_config").doc("studio_profile").set({
      ...validBusinessConfigPayload(),
      advancePercentage: 40,
      upiId: "studiopixy@okaxis",
      upiPayeeName: "Studio Pixy",
      upiQrImageUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRg==",
    })
  );
  await assertSucceeds(
    adminDb.collection("business_config").doc("studio_profile").update({
      advancePercentage: 30,
      upiQrImageUrl: "data:image/jpeg;base64,/9j/2wBDAA==",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Batch creation of order and payment in a single commit", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const batch = aliceDb.batch();
  const orderRef = aliceDb.collection("orders").doc("ord_batch_1");
  const paymentRef = aliceDb.collection("payments").doc("pay_batch_1");
  batch.set(orderRef, {
    ...validOrderPayload(CUSTOMER_UID),
    totalAmountInr: 1000,
    advancePercentage: 30,
    advanceAmountInr: 300,
    paidAmountInr: 0,
    paymentMethod: "UPI_QR",
    paymentStatus: "PENDING",
  });
  batch.set(paymentRef, validPaymentPayload(CUSTOMER_UID, "ord_batch_1"));
  await assertSucceeds(batch.commit());
});

test("Sequential order placement, customer ownership isolation, and customer profile upsert", async () => {
  const aliceDb = testEnv.authenticatedContext(CUSTOMER_UID).firestore();
  const bobDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true })
    .firestore();

  const orderId = "ord_seq_998877";
  const paymentId = "pay_seq_998877";

  // 1. Authenticated customer (Alice) places order successfully
  await assertSucceeds(
    aliceDb.collection("orders").doc(orderId).set({
      ...validOrderPayload(CUSTOMER_UID),
      totalAmountInr: 1500,
      advancePercentage: 30,
      advanceAmountInr: 450,
      paidAmountInr: 0,
      paymentMethod: "UPI_QR",
      paymentStatus: "PENDING",
    })
  );

  // 2. Customer creates initial payment for that order
  await assertSucceeds(
    aliceDb.collection("payments").doc(paymentId).set(
      validPaymentPayload(CUSTOMER_UID, orderId)
    )
  );

  // 3. Customer upserts own profile
  await assertSucceeds(
    aliceDb.collection("users").doc(CUSTOMER_UID).set({
      userId: CUSTOMER_UID,
      displayName: "Alice Customer",
      email: "alice@example.com",
      phone: "+919876543210",
      notes: "",
      orderCount: 1,
      createdAt: new Date(),
      updatedAt: new Date(),
    })
  );

  // 4. Bob CANNOT create order spoofing Alice UID
  await assertFails(
    bobDb.collection("orders").doc("ord_spoof").set({
      ...validOrderPayload(CUSTOMER_UID),
    })
  );

  // 5. Bob CANNOT read Alice's order
  await assertFails(bobDb.collection("orders").doc(orderId).get());

  // 6. Bob CANNOT update or delete Alice's order
  await assertFails(
    bobDb.collection("orders").doc(orderId).update({
      status: "CANCELLED",
    })
  );
  await assertFails(bobDb.collection("orders").doc(orderId).delete());

  // 7. Alice CANNOT modify or delete her own placed order (tamper protection)
  await assertFails(
    aliceDb.collection("orders").doc(orderId).update({
      status: "COMPLETED",
    })
  );
  await assertFails(aliceDb.collection("orders").doc(orderId).delete());

  // 8. Admin CAN read, list, and update order status
  await assertSucceeds(adminDb.collection("orders").doc(orderId).get());
  await assertSucceeds(
    adminDb.collection("orders").doc(orderId).update({
      status: "CONFIRMED",
      adminNotes: "Order accepted by Studio Pixy Admin",
      updatedAt: new Date(),
    })
  );
});



