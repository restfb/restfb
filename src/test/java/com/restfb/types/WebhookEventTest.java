/*
 * Copyright (c) 2010-2026 Mark Allen, Norbert Bartels.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package com.restfb.types;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.restfb.AbstractJsonMapperTests;
import com.restfb.json.JsonObject;
import com.restfb.types.webhook.FallBackChangeValue;
import com.restfb.types.webhook.FeedCommentValue;
import com.restfb.types.webhook.FeedPostValue;
import com.restfb.types.webhook.WebhookEvent;
import com.restfb.types.webhook.WebhookEvent.Action;
import com.restfb.types.webhook.WebhookEvent.ContentType;
import com.restfb.types.webhook.WebhookEvent.Kind;
import com.restfb.types.webhook.WebhookEvent.Source;
import com.restfb.types.webhook.WebhookObject;

class WebhookEventTest extends AbstractJsonMapperTests {

  @Test
  void classifiesMixedBatchesAndRetainsOriginalPayloads() {
    WebhookObject webhook = open("page-event-classification");
    List<WebhookEvent> events = webhook.getEvents();

    assertThat(events).extracting(WebhookEvent::getSource).containsExactly(Source.CHANGE, Source.CHANGE,
      Source.MESSAGING, Source.STANDBY, Source.CHANGE, Source.MESSAGING);
    assertThat(events).extracting(WebhookEvent::getKind).containsExactly(Kind.POST, Kind.COMMENT_REPLY, Kind.MESSAGE,
      Kind.MESSAGE, Kind.COMMENT_UNKNOWN_LEVEL, Kind.MESSAGE);
    assertThat(events).extracting(WebhookEvent::getAction).containsExactly(Action.ADD, Action.ADD, Action.ADD,
      Action.ADD, Action.REMOVE, Action.EDIT);
    assertThat(events.get(0).getContentTypes()).containsExactlyInAnyOrder(ContentType.TEXT, ContentType.IMAGE,
      ContentType.VIDEO);
    assertThat(events.get(0).getChange()).isSameAs(webhook.getEntryList().get(0).getChanges().get(0));
    assertThat(events.get(0).getChange().getValue()).isInstanceOf(FeedPostValue.class);
    assertThat(events.get(1).getContentTypes()).containsExactly(ContentType.TEXT);
    assertThat(events.get(2).getContentTypes()).containsExactlyInAnyOrder(ContentType.TEXT, ContentType.IMAGE,
      ContentType.VIDEO, ContentType.UNKNOWN);
    assertThat(events.get(2).isMessageReply()).isTrue();
    assertThat(events.get(2).isEcho()).isFalse();
    assertThat(events.get(3).isEcho()).isTrue();
    assertThat(events.get(3).getMessagingItem()).isSameAs(webhook.getEntryList().get(0).getStandby().get(0));
    assertThat(events.get(4).getContentTypes()).isEmpty();
    assertThat(events.get(5).getEntry()).isSameAs(webhook.getEntryList().get(1));
    assertThat(events.get(5).getContentTypes()).containsExactly(ContentType.TEXT);
    assertThat(events.get(5).getMessagingItem().getMessageEdit().getMid()).isEqualTo("mid.mixed");
    assertThatThrownBy(events::clear).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> events.get(0).getContentTypes().clear()).isInstanceOf(UnsupportedOperationException.class);
  }

  @ParameterizedTest
  @CsvSource({ "feed-post-add-25, POST, ADD, TEXT", "feed-post-edit, POST, EDIT, TEXT",
      "feed-post-remove-25, POST, REMOVE,", "feed-status-add-25, POST, ADD, TEXT",
      "feed-status-edited-photos, POST, EDIT, TEXT IMAGE", "feed-photo-add-25, POST, ADD, IMAGE",
      "feed-photo-remove-25, POST, REMOVE, IMAGE", "feed-video-add, POST, ADD, TEXT VIDEO",
      "feed-video-block, POST, BLOCK, TEXT VIDEO", "feed-comment-add-211, COMMENT, ADD, TEXT",
      "feed-comment-add-with-photo, COMMENT, ADD, TEXT IMAGE",
      "feed-comment-edited-with-video, COMMENT, EDIT, TEXT VIDEO", "feed-comment-remove-25, COMMENT, REMOVE,",
      "feed-album-add, ALBUM, ADD, IMAGE", "feed-share-add-25, SHARE, ADD, TEXT LINK", "feed-like-add-25, LIKE, ADD,",
      "feed-reaction-add-reply, REACTION, ADD,", "feed-event-add, FEED_EVENT, ADD,", "mention-post-add, MENTION, ADD,",
      "mention-comment-add, MENTION, ADD, TEXT", "ratings-rating-add-25, RATING, ADD, TEXT",
      "ratings-comment-edited-25, COMMENT, EDIT,", "ratings-like-add-25, LIKE, ADD,",
      "ratings-reaction-add, REACTION, ADD,", "leadgen, LEADGEN, ADD,", "unknown-change-value, UNKNOWN, UNKNOWN,",
      "messaging-message-basic, MESSAGE, ADD, TEXT", "messaging-message-isdeleted, MESSAGE, DELETE,",
      "messaging-message-isunsupported, MESSAGE, ADD, UNKNOWN", "messaging-message-reel-attachment, MESSAGE, ADD, REEL",
      "messaging-message-sticker, MESSAGE, ADD, IMAGE STICKER",
      "messaging-message-fallback-attachment, MESSAGE, ADD, UNKNOWN",
      "messaging-button-template, MESSAGE, ADD, TEMPLATE",
      "messaging-message-location-attachment, MESSAGE, ADD, LOCATION", "messaging-delivery-basic, DELIVERY, UNKNOWN,",
      "messaging-read-basic, READ, UNKNOWN,", "messaging-postback-basic, POSTBACK, UNKNOWN,",
      "messaging-reaction-1, REACTION, ADD,", "messaging-reaction-2, REACTION, REMOVE," })
  void classifiesExistingPayloads(String fixture, Kind kind, Action action, String contentTypes) {
    WebhookEvent event = open(fixture).getEvents().get(0);
    assertThat(event.getKind()).isEqualTo(kind);
    assertThat(event.getAction()).isEqualTo(action);
    if (contentTypes == null) {
      assertThat(event.getContentTypes()).isEmpty();
    } else {
      assertThat(event.getContentTypes()).extracting(ContentType::name)
        .containsExactlyInAnyOrder(contentTypes.split(" "));
    }
  }

  @Test
  void keepsTheRawFeedVerbWhenNormalizingEdits() {
    assertThat(open("feed-post-edit").getEvents().get(0).getRawVerb()).isEqualTo("edit");
    assertThat(open("feed-status-edited-25").getEvents().get(0).getRawVerb()).isEqualTo("edited");
  }

  @Test
  void preservesTheRawVerbForAnUnrecognizedPageField() {
    WebhookEvent event = open("unknown-change-value").getEvents().get(0);

    assertThat(event.getKind()).isEqualTo(Kind.UNKNOWN);
    assertThat(event.getAction()).isEqualTo(Action.UNKNOWN);
    assertThat(event.getRawVerb()).isEqualTo("remove");
  }

  @ParameterizedTest
  @CsvSource({ "music, MUSIC", "audio, AUDIO", "future_attachment, UNKNOWN" })
  void classifiesExplicitFeedAttachmentTypes(String type, ContentType contentType) {
    String json = "{\"object\":\"page\",\"entry\":[{\"changes\":[{\"field\":\"feed\",\"value\":{"
        + "\"item\":\"post\",\"verb\":\"add\",\"post\":{\"attachments\":{\"data\":[{\"type\":\"" + type
        + "\"}]}}}}]}]}";

    assertThat(map(json).getEvents().get(0).getContentTypes()).containsExactly(contentType);
  }

  @Test
  void retainsUnknownFeedAttachmentsAlongsideKnownSubattachments() {
    String json = "{\"object\":\"page\",\"entry\":[{\"changes\":[{\"field\":\"feed\",\"value\":{"
        + "\"item\":\"post\",\"verb\":\"add\",\"attachments\":{\"data\":[{\"type\":\"album\",\"subattachments\":{"
        + "\"data\":[{\"media_type\":\"photo\"},{\"media_type\":\"future_attachment\"}]}}]}}}]}]}";

    assertThat(map(json).getEvents().get(0).getContentTypes()).containsExactlyInAnyOrder(ContentType.IMAGE,
      ContentType.UNKNOWN);
  }

  @ParameterizedTest
  @CsvSource({ "story, STORY, message", "milestone, MILESTONE, title", "milestone, MILESTONE, story",
      "note, NOTE, message" })
  void classifiesAdditionalFeedItems(String item, Kind kind, String textField) {
    JsonObject value = new JsonObject().add("item", item).add("verb", "add").add(textField, "Example text");
    String json = "{\"object\":\"page\",\"entry\":[{\"changes\":[{\"field\":\"feed\",\"value\":" + value + "}]}]}";
    WebhookEvent event = map(json).getEvents().get(0);

    assertThat(event.getKind()).isEqualTo(kind);
    assertThat(event.getAction()).isEqualTo(Action.ADD);
    assertThat(event.getContentTypes()).containsExactly(ContentType.TEXT);
  }

  @Test
  void classifiesHandoffsAndPreviouslyUnrecognizedMessengerAttachments() {
    List<WebhookEvent> events = open("messaging-event-classification").getEvents();
    assertThat(events).extracting(WebhookEvent::getKind).containsExactly(Kind.HANDOFF, Kind.MESSAGE, Kind.HANDOFF,
      Kind.MESSAGE, Kind.MESSAGE, Kind.MESSAGE, Kind.MESSAGE, Kind.MESSAGE, Kind.MESSAGE);
    assertThat(events.get(0).getAction()).isEqualTo(Action.UNKNOWN);
    assertThat(events.get(0).getContentTypes()).isEmpty();
    assertThat(events.get(0).getMessagingItem().getMessage().getHandoffReason()).isEqualTo("purchase_intent");
    assertThat(events.get(0).getMessagingItem().getMessage().getAdminText()).isNotEmpty();
    assertThat(events.get(1).getAction()).isEqualTo(Action.ADD);
    assertThat(events.get(1).getContentTypes()).containsExactly(ContentType.TEXT);
    assertThat(events.get(1).getMessagingItem().getMessage().getAdminText()).isNotEmpty();
    assertThat(events.get(3).getContentTypes()).containsExactly(ContentType.SHARED_POST);
    assertThat(events.get(4).getContentTypes()).containsExactly(ContentType.APPOINTMENT_BOOKING);
    assertThat(events.get(5).getContentTypes()).containsExactlyInAnyOrder(ContentType.TEXT, ContentType.LINK);
    assertThat(events.get(6).getContentTypes()).containsExactly(ContentType.UNKNOWN);
    assertThat(events.get(7).getSource()).isEqualTo(Source.STANDBY);
    assertThat(events.get(7).isEcho()).isTrue();
    assertThat(events.get(7).getContentTypes()).containsExactly(ContentType.UNKNOWN);
    assertThat(events.get(8).getSource()).isEqualTo(Source.STANDBY);
    assertThat(events.get(8).getContentTypes()).containsExactlyInAnyOrder(ContentType.TEMPLATE, ContentType.IMAGE,
      ContentType.VIDEO);
  }

  @Test
  void preservesFieldOnlyNotificationsWithoutChangingTheMappedEntries() {
    String json = "{\"object\":\"page\",\"entry\":[{\"id\":\"123\",\"changed_fields\":[\"feed\",\"mention\"]},"
        + "{\"id\":\"456\",\"changes\":[{\"field\":\"feed\",\"value\":{\"item\":\"post\",\"verb\":\"add\"}}]}]}";
    WebhookObject webhook = map(json);
    List<WebhookEvent> events = webhook.getEvents();

    assertThat(events).extracting(WebhookEvent::getSource).containsExactly(Source.CHANGE, Source.CHANGE, Source.CHANGE);
    assertThat(events).extracting(WebhookEvent::getKind).containsExactly(Kind.UNKNOWN, Kind.UNKNOWN, Kind.POST);
    assertThat(events).extracting(WebhookEvent::getAction).containsExactly(Action.UNKNOWN, Action.UNKNOWN, Action.ADD);
    assertThat(events).extracting(event -> event.getChange().getField()).containsExactly("feed", "mention", "feed");
    assertThat(events.subList(0, 2)).allSatisfy(event -> {
      assertThat(event.getEntry()).isSameAs(webhook.getEntryList().get(0));
      assertThat(event.getChange().getValue()).isNull();
      assertThat(event.getRawVerb()).isNull();
      assertThat(event.getContentTypes()).isEmpty();
    });
    assertThat(webhook.getEntryList().get(0).getChanges()).isEmpty();
    assertThat(events.get(2).getChange()).isSameAs(webhook.getEntryList().get(1).getChanges().get(0));
  }

  @Test
  void classifiesTheRecognizablePartsOfUnknownOrSparseFeedPayloads() {
    String prefix = "{\"entry\":[{\"changes\":[";
    String changes =
        "{\"field\":\"feed\",\"value\":{\"item\":\"comment\",\"verb\":\"archive\",\"post_id\":42,\"parent_id\":\"42\"}},"
            + "{\"field\":\"feed\",\"value\":{\"item\":\"future_item\",\"verb\":\"add\"}},"
            + "{\"field\":\"feed\",\"value\":{\"item\":\"post\",\"verb\":null,\"link\":\"https://example.org/photo.jpg\"}},"
            + "{\"field\":\"feed\",\"value\":{\"item\":\"link\",\"verb\":\"add\"}}," + "{\"field\":\"feed\"}";
    List<WebhookEvent> events = map(prefix + changes + "]}]}").getEvents();

    assertThat(events).extracting(WebhookEvent::getKind).containsExactly(Kind.COMMENT, Kind.UNKNOWN, Kind.POST,
      Kind.POST, Kind.UNKNOWN);
    assertThat(events).extracting(WebhookEvent::getAction).containsExactly(Action.UNKNOWN, Action.ADD, Action.UNKNOWN,
      Action.ADD, Action.UNKNOWN);
    assertThat(events.get(0).getRawVerb()).isEqualTo("archive");
    assertThat(events.get(0).getChange().getValue()).isInstanceOf(FallBackChangeValue.class);
    assertThat(events.get(2).getContentTypes()).isEmpty();
    assertThat(events.get(3).getContentTypes()).containsExactly(ContentType.LINK);
  }

  @Test
  void mapsKnownFeedValuesIndependentlyOfTheDefaultLocale() {
    Locale previous = Locale.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("tr"));
      WebhookEvent event = open("feed-comment-edited-25").getEvents().get(0);
      assertThat(event.getChange().getValue()).isInstanceOf(FeedCommentValue.class);
      assertThat(event.getAction()).isEqualTo(Action.EDIT);
    } finally {
      Locale.setDefault(previous);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = { "instagram", "whatsapp_business_account", "threads", "user" })
  void excludesExplicitNonPageObjects(String object) {
    String payload = jsonFromClasspath("webhooks/page-event-classification").replace("\"page\"", "\"" + object + "\"");
    assertThat(map(payload).getEvents()).isEmpty();
  }

  private WebhookObject open(String filename) {
    return map(jsonFromClasspath("webhooks/" + filename));
  }

  private WebhookObject map(String json) {
    return createJsonMapper().toJavaObject(json, WebhookObject.class);
  }
}
