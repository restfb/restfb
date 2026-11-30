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

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import com.restfb.types.webhook.messaging.MessagingItem;

import lombok.Getter;

/**
 * Classification of one item from a Facebook Page webhook. The classification is a snapshot; the entry and payload
 * getters refer to the original mapped objects when available.
 *
 * @see WebhookObject#getEvents()
 */
@Getter
public final class WebhookEvent {

  public enum Source {
    CHANGE, MESSAGING, STANDBY
  }

  public enum Kind {
    POST, COMMENT, COMMENT_REPLY, COMMENT_UNKNOWN_LEVEL, MESSAGE, HANDOFF, ALBUM, SHARE, LIKE, REACTION, FEED_EVENT, STORY, MILESTONE, NOTE, MENTION, RATING, LEADGEN, DELIVERY, READ, POSTBACK, OTHER, UNKNOWN
  }

  public enum Action {
    ADD, EDIT, REMOVE, DELETE, HIDE, UNHIDE, BLOCK, UNBLOCK, MUTE, FOLLOW, UPDATE, UNKNOWN
  }

  public enum ContentType {
    TEXT, IMAGE, VIDEO, AUDIO, MUSIC, FILE, LINK, REEL, STICKER, LOCATION, TEMPLATE, STORY_MENTION, SHARED_POST, APPOINTMENT_BOOKING, UNKNOWN
  }

  private final WebhookEntry entry;
  private final Source source;
  private final Kind kind;
  private final Action action;

  /**
   * Content types evidenced by this item. An empty set means the item did not identify any content types, rather than
   * proving that the original object had no content. {@link ContentType#UNKNOWN} denotes explicitly unsupported or
   * unrecognized content and can appear alongside recognized types.
   *
   * @return an unmodifiable set of the identified content types
   */
  private final Set<ContentType> contentTypes;

  /**
   * Original Page change verb, before normalization.
   *
   * @return the verb as sent by Meta, or {@code null} if unavailable
   */
  private final String rawVerb;

  /**
   * @return the mapped change for {@link Source#CHANGE}, a change with only its field set for a {@code changed_fields}
   *         notification, or {@code null} for messaging sources
   */
  private final Change change;

  /**
   * @return the original messaging item for {@link Source#MESSAGING} or {@link Source#STANDBY}, or {@code null}
   */
  private final MessagingItem messagingItem;

  /**
   * @return whether the message is an echo of a message sent by the page
   */
  private final boolean echo;

  /**
   * @return whether the message has a {@code reply_to} payload
   */
  private final boolean messageReply;

  WebhookEvent(WebhookEntry entry, Change change, Kind kind, Action action, EnumSet<ContentType> contentTypes,
      String rawVerb) {
    this(entry, Source.CHANGE, kind, action, contentTypes, rawVerb, change, null, false, false);
  }

  WebhookEvent(WebhookEntry entry, Source source, MessagingItem item, Kind kind, Action action,
      EnumSet<ContentType> contentTypes, boolean echo, boolean messageReply) {
    this(entry, source, kind, action, contentTypes, null, null, item, echo, messageReply);
  }

  private WebhookEvent(WebhookEntry entry, Source source, Kind kind, Action action, EnumSet<ContentType> contentTypes,
      String rawVerb, Change change, MessagingItem messagingItem, boolean echo, boolean messageReply) {
    this.entry = entry;
    this.source = source;
    this.kind = kind;
    this.action = action;
    this.contentTypes = Collections.unmodifiableSet(EnumSet.copyOf(contentTypes));
    this.rawVerb = rawVerb;
    this.change = change;
    this.messagingItem = messagingItem;
    this.echo = echo;
    this.messageReply = messageReply;
  }
}
