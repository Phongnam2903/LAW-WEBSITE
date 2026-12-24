/**
 * Object storage abstraction (MinIO local / S3-compatible production). {@link StorageService}
 * is the only type meant to be used outside this package — no S3/MinIO SDK type crosses the
 * package boundary. {@link com.lawfirm.backend.document}
 * and {@link com.lawfirm.backend.media} are its callers.
 * See docs/technical-foundation/07-storage-foundation.md for the interface boundary.
 */
package com.lawfirm.backend.storage;
