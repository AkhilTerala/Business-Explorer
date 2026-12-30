-- Used by the private unread summary and unread-only cursor feed.
CREATE INDEX notification_unread_feed ON notification(recipient_id,created_at DESC,id DESC)
    WHERE read_at IS NULL;
