# Design: MinIO Photo Proxy + Photo Removal via Update

**Date:** 2026-03-20
**Status:** Approved
**Approach:** Backend Proxy (Option A)

## Problem

Photos uploaded to MinIO are not loading in the frontend. The backend stores full MinIO URLs
(e.g., `http://localhost:9000/safralogic/uuid-file.jpg`) in the `fotos` JSON column. These URLs
are internal to the server and inaccessible from the browser.

Additionally, there is no mechanism to remove photos — the frontend removes photos locally from
`draftVisitPhotos` but the PUT update endpoint does not include photos, so removals never reach
the backend or MinIO.

## Solution

### 1. Backend Proxy Endpoint

New endpoint `GET /api/v1/visits/photos/{objectKey}` (public, no auth):
- Fetches the object from MinIO via SDK (`getObject`)
- Streams the bytes to the browser with correct Content-Type
- The objectKey is a UUID-prefixed filename (opaque, hard to guess)
- Frontend uses this URL as `<img src="...">`

### 2. Store objectKey Instead of Full URL

Change `UploadVisitPhotoService` to save only the objectKey (e.g., `uuid-file.jpg`)
instead of the full MinIO URL. The proxy URL is constructed by the frontend.

**Backward compatibility:** `MinioStorageService.extractObjectKey()` detects if a value
is a full URL or plain objectKey and normalizes to objectKey. No data migration needed.

### 3. Photo Removal via Update (Model 1)

Add `List<String> fotos` to `UpdateVisitRequest` — the list of remaining objectKeys.
The `UpdateVisitService` diffs against the current DB state and deletes removed photos
from MinIO.

**Order:** Update DB first (source of truth), then delete from MinIO with warning log
on failure (orphan objects are preferable to broken references).

## Components

### Backend Changes

| Component | Change |
|---|---|
| `MinioStorageService` | + `delete(objectKey)`, + `getObjectStream(objectKey)`, + `extractObjectKey(value)` |
| `UploadVisitPhotoService` | Save objectKey instead of full URL; remove MinioProperties/ObjectMapper deps |
| `UpdateVisitRequest` | + `List<String> fotos` (nullable, optional) |
| `UpdateVisitDomainRequest` | + `List<String> fotos` |
| `UpdateVisitService` | + diff fotos logic, call MinioStorageService.delete() for removed keys |
| `Visit` (domain entity) | + `setFotos(String fotosJson)` method |
| `VisitController` | + `GET /visits/photos/{objectKey}` proxy endpoint |
| `VisitApiMapper` | Remove jsonToFotoList URL→proxy conversion; return objectKeys as-is |
| `SecurityConfig` | Add `/api/v1/visits/photos/**` to `permitAll()` |

### Frontend Changes

| Component | Change |
|---|---|
| `visit-service.js` `mapFromBackend()` | Build proxy URL: `baseUrl + '/visits/photos/' + key` |
| `visit-service.js` `mapUpdateToBackend()` | Include `fotos`: remaining objectKeys (non-rawFile photos) |
| `field-detail-visits.js` save handler | Pass `draftVisitPhotos` (existing photos) in data for update |

## Data Flow

### Upload
```
POST /visits/{id}/photos (multipart)
  -> MinioStorageService.upload() -> objectKey
  -> UploadVisitPhotoService: append objectKey to fotos JSON -> save DB
  -> Response: fotos: ["uuid-old.jpg", "uuid-new.jpg"]
  -> Frontend: mapFromBackend -> dataUrl = baseUrl + '/visits/photos/' + key
```

### Display Image
```
<img src="http://host/api/v1/visits/photos/uuid-file.jpg">
  -> VisitController.getPhoto(objectKey)
  -> MinioStorageService.getObjectStream(objectKey)
  -> Stream bytes with Content-Type to browser
```

### Update with Removal (Model 1)
```
PUT /visits/{id}
  body: { ..., fotos: ["uuid-old.jpg"] }   (uuid-new.jpg was removed)
  -> UpdateVisitService:
       DB fotos: ["uuid-old.jpg", "uuid-new.jpg"]
       Request fotos: ["uuid-old.jpg"]
       Diff -> removed: ["uuid-new.jpg"]
       1. Save DB with ["uuid-old.jpg"]
       2. MinioStorageService.delete("uuid-new.jpg") (log warning on failure)
```

## Error Handling

| Scenario | Strategy |
|---|---|
| Proxy: objectKey not found in MinIO | 404 Not Found |
| Proxy: MinIO unavailable | 503 Service Unavailable |
| Update: MinIO delete fails | Update DB anyway + log warning (orphan OK) |

## Tests

| Test | Scenarios |
|---|---|
| `UpdateVisitServiceTest` | + photos removed via diff; + MinIO delete failure logged |
| `UploadVisitPhotoServiceTest` | Adjust: saves objectKey, not full URL |
| `VisitControllerTest` | + proxy returns image bytes; + proxy 404 for missing key |
