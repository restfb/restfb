![](https://img.shields.io/github/last-commit/restfb/restfb?style=for-the-badge)
![](https://img.shields.io/github/actions/workflow/status/restfb/restfb/sonar.yml?style=for-the-badge)

# RestFB (http://restfb.com)
## What it is

RestFB is a pure Java Facebook Graph API client with no external dependencies.

It was created by [Mark Allen](http://revetkn.com) and is maintained by [Norbert Bartels](https://www.phpmonkeys.de/) along with a worldwide team of contributors.

## Licensing

RestFB uses other open-source software - see the `LICENSE.*.txt` files. 
RestFB itself is open source software released under the terms of the MIT License.

## Installation

RestFB is a single JAR - just drop it into your app and you're ready to go. Download it from Maven Central:

[![Maven Central](https://img.shields.io/maven-central/v/com.restfb/restfb.svg?label=Latest%20Release&style=for-the-badge)](https://mvnrepository.com/artifact/com.restfb/restfb)

## Building it Yourself

Builds require JDK 17 or newer. RestFB artifacts still target Java 11.

Just type

    mvn package

and the jars will be built and can be found in the `target` folder.

Code formatting is checked during `mvn verify`. You can also run it directly:

    mvn spotless:check

To apply the configured Eclipse formatter, run:

    mvn spotless:apply

## Usage and examples

We provide well-curated [documentation](https://restfb.com/documentation/) with many code examples. These 
are all clearly commented and give a good overview of the functionality RestFB provides.

Additionally, you can take a look at the integration tests [here](https://github.com/restfb/restfb/tree/master/src/test/java/com/restfb/integration) on GitHub. Some interesting use cases are exercised there and you can get a good idea of the different features that are provided by RestFB.

There is also the [example project](https://github.com/restfb/restfb-examples) on GitHub. It contains a suite of tools that can be triggered via Maven calls. Additionally, for the fetching and publishing example, you can find
a JavaFX code sample, that shows how you can use an embedded browser to fetch a user access token.

### Classify Facebook Page webhook events

After mapping the received JSON, use `WebhookObject#getEvents()` to inspect feed changes and Messenger events,
including standby items:

```java
import com.restfb.DefaultJsonMapper;
import com.restfb.types.webhook.WebhookEvent;
import com.restfb.types.webhook.WebhookObject;

WebhookObject webhook = new DefaultJsonMapper().toJavaObject(json, WebhookObject.class);
for (WebhookEvent event : webhook.getEvents()) {
  if (event.getKind() == WebhookEvent.Kind.COMMENT_REPLY && event.getAction() == WebhookEvent.Action.ADD) {
    System.out.println("New comment reply on page " + event.getEntry().getId());
  }
  if (event.getContentTypes().containsAll(
      java.util.Set.of(WebhookEvent.ContentType.IMAGE, WebhookEvent.ContentType.VIDEO))) {
    System.out.println("This event includes evidence of both an image and a video.");
  }
}
```

`getChange()` and `getMessagingItem()` give access to the original mapped payload. `getRawVerb()` preserves
the original Page change verb when available; `edit` and `edited` both classify as `EDIT`. When Meta omits the
IDs needed to distinguish a top-level comment from a reply, the event is `COMMENT_UNKNOWN_LEVEL`.
If **Include Values** is disabled, `getChange().getField()` still gives the changed field name, with kind and action
set to `UNKNOWN`.
Content types describe what Meta included in the notification. For example, a deleted post can have an empty
content set. For a more complete view of an accessible post, applications can query the Graph API for `attachments`.
An attachment explicitly typed as `music` is classified as `MUSIC`; an `audio` attachment is classified as `AUDIO`.

Messenger handoff notices without an underlying message classify as `HANDOFF`. The original message payload
provides `getAdminText()` and, when available, `getHandoffReason()`. Applications using the existing
`WebhookMessagingListener` can also override `messageEdit(...)` to receive notifications from the `messaging` list.

## Sponsors and Backers

You like RestFB and you like to support the development, but you cannot contribute any code? Then we have good news for 
you. We added the *sponsor* button to this repository, and you can join the list of sponsors with a simple click.

Please check the different tiers. We have a suitable for everyone. Depending on the tier, you even get a place 
on the official [RestFB](https://restfb.com) website with your name, company logo, link and more. 

## Getting in touch

Facebook has suspended the RestFB page without providing any clear or understandable reason for the action.
Therefore we cannot provide support via Facebook anymore - sounds strange, but it is what it is.

* **[GitHub Issues](https://github.com/restfb/restfb/issues/new)**: If you have ideas, bugs, or problems with RestFB, just open a new issue.
* **[Bluesky](https://bsky.app/profile/restfb.com)**: You can follow us on BlueSky to get the latest updates.
* **[LinkedIn](https://www.linkedin.com/company/restfb/)**: You can get in touch with us here and get the latest updates:
* **[Stackoverflow](https://stackoverflow.com/questions/tagged/restfb)**: Questions about RestFB are answered on Stackoverflow. We'll help you there, too.
* **[Google Groups](http://groups.google.com/group/restfb)**: If you'd like to talk to other RestFB users, just send a message to our Google Group!
