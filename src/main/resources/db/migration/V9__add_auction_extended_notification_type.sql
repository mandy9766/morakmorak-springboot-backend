ALTER TABLE notification
    DROP CHECK chk_notification_type;

ALTER TABLE notification
    ADD CONSTRAINT chk_notification_type
        CHECK (type IN (
            'DONATION_SELECTED',
            'BID_OUTBID',
            'AUCTION_WON',
            'BUY_NOW_CONFIRMED',
            'PAYMENT_COMPLETED',
            'SETTLEMENT_COMPLETED',
            'TRADE_CANCELED',
            'CHAT_NEW_MESSAGE',
            'REPORT_PROCESSED',
            'AUCTION_EXTENDED'
        ));
