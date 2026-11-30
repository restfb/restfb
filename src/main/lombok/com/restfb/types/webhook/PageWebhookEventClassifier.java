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
package com.restfb.types.webhook;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

import com.restfb.json.JsonObject;
import com.restfb.json.JsonValue;
import com.restfb.types.webhook.WebhookEvent.Action;
import com.restfb.types.webhook.WebhookEvent.ContentType;
import com.restfb.types.webhook.WebhookEvent.Kind;
import com.restfb.types.webhook.WebhookEvent.Source;
import com.restfb.types.webhook.messaging.ElementItem;
import com.restfb.types.webhook.messaging.MessageEditItem;
import com.restfb.types.webhook.messaging.MessageItem;
import com.restfb.types.webhook.messaging.MessageReaction;
import com.restfb.types.webhook.messaging.MessagingAttachment;
import com.restfb.types.webhook.messaging.MessagingItem;
import com.restfb.types.webhook.messaging.MessagingPayload;

final class PageWebhookEventClassifier {

  private PageWebhookEventClassifier() {}

  static List<WebhookEvent> classify(WebhookObject webhook) {
    if ((webhook.getObject() != null && !webhook.isPage()) || webhook.getEntryList() == null) {
      return List.of();
    }

    List<WebhookEvent> events = new ArrayList<>();
    for (WebhookEntry entry : webhook.getEntryList()) {
      if (entry == null) {
        continue;
      }
      addChangeEvents(events, entry);
      addMessagingEvents(events, entry, entry.getMessaging(), Source.MESSAGING);
      addMessagingEvents(events, entry, entry.getStandby(), Source.STANDBY);
    }
    return List.copyOf(events);
  }

  private static void addChangeEvents(List<WebhookEvent> events, WebhookEntry entry) {
    List<Change> changes = entry.getChanges();
    if (changes != null && !changes.isEmpty()) {
      for (Change change : changes) {
        if (change != null) {
          events.add(classifyChange(entry, change));
        }
      }
    } else if (entry.getChangedFields() != null) {
      for (String field : entry.getChangedFields()) {
        if (field != null) {
          Change change = new Change();
          change.setField(field);
          events.add(classifyChange(entry, change));
        }
      }
    }
  }

  private static WebhookEvent classifyChange(WebhookEntry entry, Change change) {
    EnumSet<ContentType> content = EnumSet.noneOf(ContentType.class);
    String field = change.getField();
    JsonObject value = change.getRawObjectValue();
    String verb = value == null ? null : string(value.get("verb"));
    if (!"feed".equals(field) && !"mention".equals(field) && !"ratings".equals(field) && !"leadgen".equals(field)) {
      ChangeValue mappedValue = change.getValue();
      Kind kind = mappedValue == null || mappedValue instanceof FallBackChangeValue ? Kind.UNKNOWN : Kind.OTHER;
      return new WebhookEvent(entry, change, kind, Action.UNKNOWN, content, verb);
    }

    if (value == null) {
      return new WebhookEvent(entry, change, Kind.UNKNOWN, Action.UNKNOWN, content, null);
    }

    Action action = feedAction(verb);
    if ("leadgen".equals(field)) {
      // A lead ID identifies a lead created by a form submission. These notifications normally omit the verb.
      if (verb == null && id(value.get("leadgen_id")) != null) {
        action = Action.ADD;
      }
      return new WebhookEvent(entry, change, Kind.LEADGEN, action, content, verb);
    }

    String item = string(value.get("item"));
    addMediaType(content, item);
    addFeedContent(content, value);
    Kind kind = changeKind(field, item, value);
    if (kind == Kind.RATING) {
      addText(content, string(value.get("review_text")));
    }
    if (kind == Kind.MILESTONE) {
      addText(content, string(value.get("title")));
      addText(content, string(value.get("story")));
    }
    if (kind == Kind.SHARE && isPresent(string(value.get("link")))) {
      content.add(ContentType.LINK);
    }
    if (kind == Kind.POST || kind == Kind.SHARE || kind == Kind.STORY || kind == Kind.MILESTONE || kind == Kind.NOTE) {
      JsonValue post = value.get("post");
      if (post != null && post.isObject()) {
        addFeedContent(content, post.asObject());
      }
    }
    return new WebhookEvent(entry, change, kind, action, content, verb);
  }

  private static Kind changeKind(String field, String item, JsonObject value) {
    switch (field) {
    case "mention":
      return Kind.MENTION;
    case "ratings":
      switch (normalize(item)) {
      case "RATING":
        return Kind.RATING;
      case "COMMENT":
        return commentKind(value);
      case "LIKE":
        return Kind.LIKE;
      case "REACTION":
        return Kind.REACTION;
      default:
        return Kind.UNKNOWN;
      }
    default:
      return feedKind(item, value);
    }
  }

  private static Kind commentKind(JsonObject value) {
    Boolean reply = FeedCommentValue.isReply(id(value.get("post_id")), id(value.get("parent_id")));
    if (reply == null) {
      return Kind.COMMENT_UNKNOWN_LEVEL;
    }
    return reply ? Kind.COMMENT_REPLY : Kind.COMMENT;
  }

  private static Kind feedKind(String item, JsonObject value) {
    switch (normalize(item)) {
    case "POST":
    case "STATUS":
    case "PHOTO":
    case "VIDEO":
    case "LINK":
      return Kind.POST;
    case "COMMENT":
      return commentKind(value);
    case "ALBUM":
    case "PHOTO-ALBUM":
      return Kind.ALBUM;
    case "SHARE":
      return Kind.SHARE;
    case "LIKE":
      return Kind.LIKE;
    case "REACTION":
      return Kind.REACTION;
    case "EVENT":
      return Kind.FEED_EVENT;
    case "STORY":
      return Kind.STORY;
    case "MILESTONE":
      return Kind.MILESTONE;
    case "NOTE":
      return Kind.NOTE;
    default:
      return Kind.UNKNOWN;
    }
  }

  private static Action feedAction(String verb) {
    String normalized = normalize(verb);
    if ("EDITED".equals(normalized)) {
      return Action.EDIT;
    }
    try {
      return Action.valueOf(normalized);
    } catch (IllegalArgumentException ignored) {
      return Action.UNKNOWN;
    }
  }

  private static void addFeedContent(EnumSet<ContentType> content, JsonObject value) {
    addText(content, string(value.get("message")));
    if (isPresent(string(value.get("photo"))) || id(value.get("photo_id")) != null || hasEntries(value.get("photos"))
        || hasEntries(value.get("photo_ids"))) {
      content.add(ContentType.IMAGE);
    }
    if (isPresent(string(value.get("video"))) || id(value.get("video_id")) != null) {
      content.add(ContentType.VIDEO);
    }
    addMediaType(content, string(value.get("type")));
    addMediaType(content, string(value.get("status_type")));
    addFeedAttachments(content, value.get("attachments"));
  }

  private static boolean addFeedAttachments(EnumSet<ContentType> content, JsonValue attachments) {
    if (attachments != null && attachments.isObject()) {
      attachments = attachments.asObject().get("data");
    }
    if (attachments == null || !attachments.isArray()) {
      return false;
    }

    boolean hasRecognizedType = false;
    for (JsonValue value : attachments.asArray()) {
      if (!value.isObject()) {
        continue;
      }
      JsonObject attachment = value.asObject();
      String media = string(attachment.get("media_type"));
      String attachmentType = string(attachment.get("type"));
      ContentType type = mediaType(media);
      if (type == null) {
        type = mediaType(attachmentType);
      }
      boolean hasRecognizedChild = addFeedAttachments(content, attachment.get("subattachments"));
      if (type != null) {
        content.add(type);
      } else if (!hasRecognizedChild && (isPresent(media) || isPresent(attachmentType))) {
        content.add(ContentType.UNKNOWN);
      }
      hasRecognizedType |= type != null || hasRecognizedChild;
    }
    return hasRecognizedType;
  }

  private static void addMessagingEvents(List<WebhookEvent> events, WebhookEntry entry, List<MessagingItem> items,
      Source source) {
    if (items != null) {
      for (MessagingItem item : items) {
        if (item != null) {
          events.add(classifyMessaging(entry, item, source));
        }
      }
    }
  }

  private static WebhookEvent classifyMessaging(WebhookEntry entry, MessagingItem item, Source source) {
    EnumSet<ContentType> content = EnumSet.noneOf(ContentType.class);
    MessageEditItem edit = item.getMessageEdit();
    MessageItem message = item.getMessage();
    if (edit != null) {
      addText(content, edit.getText());
      return new WebhookEvent(entry, source, item, Kind.MESSAGE, Action.EDIT, content, false, false);
    }
    if (message != null) {
      if (message.isHandoffOnly()) {
        return new WebhookEvent(entry, source, item, Kind.HANDOFF, Action.UNKNOWN, content, false, false);
      }
      addMessageContent(content, message);
      Action action = Boolean.TRUE.equals(message.getIsDeleted()) ? Action.DELETE : Action.ADD;
      return new WebhookEvent(entry, source, item, Kind.MESSAGE, action, content, message.isEcho(), message.isReply());
    }
    if (item.getReaction() != null) {
      MessageReaction.Action reaction = item.getReaction().getAction();
      Action action = Action.UNKNOWN;
      if (reaction != null) {
        action = reaction == MessageReaction.Action.REACT ? Action.ADD : Action.REMOVE;
      }
      return new WebhookEvent(entry, source, item, Kind.REACTION, action, content, false, false);
    }
    return new WebhookEvent(entry, source, item, otherMessagingKind(item), Action.UNKNOWN, content, false, false);
  }

  private static Kind otherMessagingKind(MessagingItem item) {
    if (item.getDelivery() != null) {
      return Kind.DELIVERY;
    }
    if (item.getRead() != null) {
      return Kind.READ;
    }
    if (item.getPostback() != null) {
      return Kind.POSTBACK;
    }
    return item.getItem() != null || item.hasPriorMessage() ? Kind.OTHER : Kind.UNKNOWN;
  }

  private static void addMessageContent(EnumSet<ContentType> content, MessageItem message) {
    addText(content, message.getText());
    if (Boolean.TRUE.equals(message.getIsUnsupported())) {
      content.add(ContentType.UNKNOWN);
    }
    if (isPresent(message.getStickerId())) {
      content.add(ContentType.STICKER);
    }
    if (message.getAttachments() != null) {
      for (MessagingAttachment attachment : message.getAttachments()) {
        if (attachment != null) {
          addMessageAttachment(content, attachment);
        }
      }
    }
  }

  private static void addMessageAttachment(EnumSet<ContentType> content, MessagingAttachment attachment) {
    MessagingPayload payload = attachment.getPayload();
    ContentType type = messageAttachmentType(attachment, payload);
    content.add(type);
    if (payload == null) {
      return;
    }
    if (isPresent(payload.getStickerId())) {
      content.add(ContentType.STICKER);
    }
    if (type == ContentType.TEMPLATE && "media".equals(payload.getTemplateType()) && payload.getElements() != null) {
      for (ElementItem element : payload.getElements()) {
        if (element != null) {
          ContentType elementType = mediaType(element.getMediaType());
          content.add(elementType != null ? elementType : ContentType.UNKNOWN);
        }
      }
    }
  }

  private static ContentType messageAttachmentType(MessagingAttachment attachment, MessagingPayload payload) {
    switch (normalize(attachment.getType())) {
    case "POST":
    case "IG_POST":
      return ContentType.SHARED_POST;
    case "APPOINTMENT_BOOKING":
      return ContentType.APPOINTMENT_BOOKING;
    case "FALLBACK":
      // Unsupported echoes can include a top-level URL. A preview supplies its URL inside the payload.
      return payload != null && isPresent(payload.getUrl()) ? ContentType.LINK : ContentType.UNKNOWN;
    default:
      ContentType type = mediaType(attachment.getType());
      return type != null ? type : ContentType.UNKNOWN;
    }
  }

  private static void addText(EnumSet<ContentType> content, String text) {
    if (isPresent(text)) {
      content.add(ContentType.TEXT);
    }
  }

  private static void addMediaType(EnumSet<ContentType> content, String type) {
    ContentType media = mediaType(type);
    if (media != null) {
      content.add(media);
    }
  }

  private static ContentType mediaType(String type) {
    switch (normalize(type)) {
    case "PHOTO":
    case "IMAGE":
    case "ADDED_PHOTOS":
    case "COVER_PHOTO":
    case "ANIMATED_IMAGE_AUTOPLAY":
      return ContentType.IMAGE;
    case "VIDEO":
    case "ADDED_VIDEO":
    case "VIDEO_AUTOPLAY":
      return ContentType.VIDEO;
    case "REEL":
    case "IG_REEL":
      return ContentType.REEL;
    case "AUDIO":
      return ContentType.AUDIO;
    case "MUSIC":
      return ContentType.MUSIC;
    case "FILE":
      return ContentType.FILE;
    case "LINK":
      return ContentType.LINK;
    case "STICKER":
      return ContentType.STICKER;
    case "LOCATION":
      return ContentType.LOCATION;
    case "TEMPLATE":
      return ContentType.TEMPLATE;
    case "STORY_MENTION":
      return ContentType.STORY_MENTION;
    default:
      return null;
    }
  }

  private static boolean hasEntries(JsonValue value) {
    return value != null && value.isArray() && !value.asArray().isEmpty();
  }

  private static String id(JsonValue value) {
    if (value != null && value.isNumber()) {
      return value.toString();
    }
    String id = string(value);
    return isPresent(id) ? id : null;
  }

  private static String string(JsonValue value) {
    return value != null && value.isString() ? value.asString() : null;
  }

  private static boolean isPresent(String value) {
    return value != null && !value.isBlank();
  }

  private static String normalize(String value) {
    return value != null ? value.toUpperCase(Locale.ROOT) : "";
  }
}
