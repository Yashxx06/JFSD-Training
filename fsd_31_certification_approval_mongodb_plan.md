# FSD-31 – Certification Approval Management System
## MongoDB Database Plan

> This is a proposed database design for the FSD-31 assignment. The assignment specifies APPLICANT and VERIFIER roles, JWT authentication, database persistence, certification request submission, verifier validation (verify or reject), and the critical rule that each certification request can be verified only once (once verified or rejected, no further action is allowed). The collection structure below is a practical implementation plan, not a schema prescribed by the assignment.

## 1. Collections and sample-document overview

| # | Collection name | Main purpose | Important fields |
|---|---|---|---|
| 1 | `users` | Stores APPLICANT and VERIFIER accounts for login and role-based authorization. | `_id`, `name`, `email`, `passwordHash`, `role`, `createdAt`, `updatedAt` |
| 2 | `certificationRequests` | Stores certification requests, required details, current status, applicant reference, and verifier resolution details. | `_id`, `title`, `issuingOrganization`, `credentialId`, `issueDate`, `documentUrl`, `status`, `applicantId`, `verifiedBy`, `remarks`, `createdAt`, `updatedAt`, `verifiedAt` |
| 3 | `verificationLogs` | Records verification/rejection actions for traceability and audit purposes (recommended addition). | `_id`, `requestId`, `verifierId`, `action`, `previousStatus`, `newStatus`, `remarks`, `createdAt` |

### Suggested status values

- `PENDING` – certification request has been submitted by an applicant and is awaiting review.
- `VERIFIED` – certification request has been approved/verified by a verifier (terminal state).
- `REJECTED` – certification request has been rejected by a verifier (terminal state).

**State Transition Rule (Critical):** A request starts in `PENDING` and can transition **only once** to either `VERIFIED` or `REJECTED`. Once in `VERIFIED` or `REJECTED`, the record is locked against any further verification, rejection, or status modification. This rule must be strictly enforced in the backend.

## 2. Collection purpose

| Collection name | Purpose of the collection |
|---|---|
| `users` | Holds user account details and the role (`APPLICANT` or `VERIFIER`). Backend role checks restrict access. Store only a password hash, never a plain-text password. |
| `certificationRequests` | Holds the certification details, current verification status (`PENDING`, `VERIFIED`, `REJECTED`), applicant reference, and verifier decision details. This collection is the single source of truth for request state. |
| `verificationLogs` | Stores an immutable audit record of the verification or rejection decision made by a verifier. This is a recommended audit-trail feature, not explicitly required by the assignment. |

## 3. Simple ER diagram

MongoDB is document-oriented, so this is a logical relationship diagram rather than a relational SQL schema.

```mermaid
erDiagram
    USERS ||--o{ CERTIFICATION_REQUESTS : "submits"
    USERS ||--o{ CERTIFICATION_REQUESTS : "verifies/rejects"
    USERS ||--o{ VERIFICATION_LOGS : "performs"
    CERTIFICATION_REQUESTS ||--o| VERIFICATION_LOGS : "has audit log"

    USERS {
        ObjectId _id PK
        string name
        string email
        string passwordHash
        string role
        date createdAt
        date updatedAt
    }

    CERTIFICATION_REQUESTS {
        ObjectId _id PK
        string title
        string issuingOrganization
        string credentialId
        date issueDate
        string documentUrl
        string status
        ObjectId applicantId FK
        ObjectId verifiedBy FK
        string remarks
        date createdAt
        date updatedAt
        date verifiedAt
    }

    VERIFICATION_LOGS {
        ObjectId _id PK
        ObjectId requestId FK
        ObjectId verifierId FK
        string action
        string previousStatus
        string newStatus
        string remarks
        date createdAt
    }
```

## 4. Relationship table

| Relation (between collections) | Type | Field |
|---|---|---|
| `users` → `certificationRequests` (applicant submits request) | One-to-Many (1:N) | `certificationRequests.applicantId` references `users._id` |
| `users` → `certificationRequests` (verifier reviews request) | One-to-Many (1:N) | `certificationRequests.verifiedBy` references `users._id` |
| `users` → `verificationLogs` (verifier performs action) | One-to-Many (1:N) | `verificationLogs.verifierId` references `users._id` |
| `certificationRequests` → `verificationLogs` (request has verification record) | One-to-One (1:1) | `verificationLogs.requestId` references `certificationRequests._id` |

## 5. Sample MongoDB documents

ObjectId values below are represented as 24-character strings in JSON. Convert them to actual MongoDB `ObjectId` values when inserting if your application uses BSON references.

### `users`

```json
{
  "_id": "665100000000000000000001",
  "name": "Arjun Applicant",
  "email": "arjun@example.com",
  "passwordHash": "$2b$10$exampleHashedPassword",
  "role": "APPLICANT",
  "createdAt": "2026-12-04T10:00:00.000Z",
  "updatedAt": "2026-12-04T10:00:00.000Z"
}
```

```json
{
  "_id": "665100000000000000000002",
  "name": "Priya Verifier",
  "email": "priya@example.com",
  "passwordHash": "$2b$10$exampleHashedPassword",
  "role": "VERIFIER",
  "createdAt": "2026-12-04T10:00:00.000Z",
  "updatedAt": "2026-12-04T10:00:00.000Z"
}
```

### `certificationRequests` (Pending state)

```json
{
  "_id": "666100000000000000000001",
  "title": "AWS Certified Solutions Architect – Associate",
  "issuingOrganization": "Amazon Web Services",
  "credentialId": "AWS-SAA-987654321",
  "issueDate": "2026-10-15T00:00:00.000Z",
  "documentUrl": "https://example.com/certificates/aws-saa-987654321.pdf",
  "status": "PENDING",
  "applicantId": "665100000000000000000001",
  "verifiedBy": null,
  "remarks": null,
  "createdAt": "2026-12-04T10:15:00.000Z",
  "updatedAt": "2026-12-04T10:15:00.000Z",
  "verifiedAt": null
}
```

### `certificationRequests` (After single-action verification)

```json
{
  "_id": "666100000000000000000001",
  "title": "AWS Certified Solutions Architect – Associate",
  "issuingOrganization": "Amazon Web Services",
  "credentialId": "AWS-SAA-987654321",
  "issueDate": "2026-10-15T00:00:00.000Z",
  "documentUrl": "https://example.com/certificates/aws-saa-987654321.pdf",
  "status": "VERIFIED",
  "applicantId": "665100000000000000000001",
  "verifiedBy": "665100000000000000000002",
  "remarks": "Credential ID validated against issuer registry.",
  "createdAt": "2026-12-04T10:15:00.000Z",
  "updatedAt": "2026-12-04T11:30:00.000Z",
  "verifiedAt": "2026-12-04T11:30:00.000Z"
}
```

### `verificationLogs`

```json
{
  "_id": "667100000000000000000001",
  "requestId": "666100000000000000000001",
  "verifierId": "665100000000000000000002",
  "action": "VERIFIED",
  "previousStatus": "PENDING",
  "newStatus": "VERIFIED",
  "remarks": "Credential ID validated against issuer registry.",
  "createdAt": "2026-12-04T11:30:00.000Z"
}
```

## 6. Important implementation rules

1. **Authentication:** Hash passwords (for example, with `bcrypt`) and issue a JWT after successful login. Never store plain-text passwords.
2. **Authorization:** Protected backend routes must validate the JWT and verify the user's role on the server. Hiding or disabling buttons on the frontend alone is insufficient.
3. **Applicant ownership:** An `APPLICANT` may submit certification requests and view only their own requests. Derive `applicantId` from the authenticated JWT payload rather than trusting client-supplied IDs.
4. **Verifier permissions:** Only a `VERIFIER` may view all certification requests across applicants and perform verify/reject actions. Derive `verifiedBy` from the authenticated JWT payload.
5. **Single-verification rule (critical):** Each certification request can be acted upon **only once**. Before updating a request's status to `VERIFIED` or `REJECTED`, ensure its current status is `PENDING`. Use an atomic conditional update in MongoDB (e.g., `findOneAndUpdate({ _id: requestId, status: "PENDING" }, { $set: { status, verifiedBy, remarks, verifiedAt } })`). If no document matches, return an HTTP `400` or `409 Conflict` error indicating the request has already been processed. This prevents race conditions and double verification.
6. **Dynamic status:** Fetch certification request statuses directly from MongoDB for all API responses; never hardcode or mock state in the frontend.
7. **Database persistence:** Persist all user accounts and certification requests in MongoDB. In-memory arrays or hardcoded data are strictly prohibited.
8. **Environment variables:** Store sensitive configuration such as `MONGO_URI`, `JWT_SECRET`, and `PORT` in `.env` files and never commit them to version control.
9. **Workflow consistency:** If implementing `verificationLogs`, ensure the log creation and status update remain consistent (e.g., via MongoDB transactions or sequential error handling).
10. **Indexes:** Create a unique index on `users.email`, a unique index on `verificationLogs.requestId` (reinforcing the single-action rule at the DB level), and query indexes on `certificationRequests.applicantId` and `certificationRequests.status`.

## 7. Suggested MongoDB indexes

| Collection | Index | Reason |
|---|---|---|
| `users` | `{ "email": 1 }` unique | Prevent duplicate account registration and speed up login queries. |
| `certificationRequests` | `{ "applicantId": 1, "createdAt": -1 }` | Efficiently retrieve all certification requests submitted by a specific applicant. |
| `certificationRequests` | `{ "status": 1, "createdAt": -1 }` | Filter pending, verified, and rejected requests on the verifier dashboard. |
| `verificationLogs` | `{ "requestId": 1 }` unique | Guarantee at the database level that a certification request can only have one verification action log. |

## 8. Scope notes

- The assignment explicitly requires `APPLICANT` and `VERIFIER` roles. Do not add additional roles unless specifically needed.
- The critical business rule is **single-action enforcement**: once a request is `VERIFIED` or `REJECTED`, any subsequent attempt to verify or reject it must be blocked by the backend.
- `verificationLogs` is a recommended audit-trail enhancement, not an explicit requirement of the assignment.
- Keep the implementation focused on strict role-based access control, atomic state transitions in MongoDB, dynamic status rendering, and clean end-to-end execution.