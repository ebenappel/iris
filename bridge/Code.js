/**
 * Wattle Google Bridge v1.1.0
 * Unified $0 backend for FileWorks, Iris, WattleWrite, and CineVault.
 */

const BRIDGE_VERSION = '1.2.0';
const DEFAULT_FOLDER_NAME = 'Wattle Suite';
const MAX_DOWNLOAD_BYTES = 15 * 1024 * 1024; // 15 MB mobile-safe limit
const DEFAULT_MAX_BODY_CHARS = 20000;
const MAX_AUTH_FAILURES = 5;
const LOCKOUT_DURATION_MS = 15 * 60 * 1000; // 15 minutes
const DAILY_SEND_CAP = 15;
const METADATA_LOG_MAX_ENTRIES = 100;
const PROP_AUTH_FAILURES = 'BRIDGE_AUTH_FAILURES';
const PROP_LOCKOUT_UNTIL = 'BRIDGE_LOCKOUT_UNTIL_MS';
const PROP_SEND_CAP_PREFIX = 'BRIDGE_SEND_CAP_';
const PROP_METADATA_LOG = 'BRIDGE_METADATA_LOG';
const PROP_DRAFT_IDS = 'BRIDGE_KNOWN_DRAFTS';

function doGet() {
  return jsonResponse({
    ok: true,
    service: 'Wattle Google Bridge',
    version: BRIDGE_VERSION,
    status: 'ok',
    timeZone: Session.getScriptTimeZone() || 'Australia/Sydney'
  });
}

function doPost(e) {
  let actionName = 'unknown';
  try {
    if (!e || !e.postData || !e.postData.contents) {
      return jsonResponse({ ok: false, error: 'Empty request body.' });
    }

    const props = PropertiesService.getScriptProperties();
    const nowMs = Date.now();
    const lockoutUntilMs = Number(props.getProperty(PROP_LOCKOUT_UNTIL) || '0');
    if (lockoutUntilMs > nowMs) {
      const remainingMin = Math.ceil((lockoutUntilMs - nowMs) / 60000);
      appendMetadataLog_(props, 'auth_lockout', '429_locked');
      return jsonResponse({
        ok: false,
        statusCode: 429,
        error: 'Too many failed token attempts. Locked out for ' + remainingMin + ' minute(s).'
      });
    }

    const req = JSON.parse(e.postData.contents);
    actionName = String(req.action || 'unknown');
    const expectedToken = props.getProperty('BRIDGE_TOKEN');

    if (!expectedToken) {
      return jsonResponse({
        ok: false,
        error: 'BRIDGE_TOKEN is not set in Script Properties.'
      });
    }

    if (!req.token || req.token !== expectedToken) {
      const failures = Number(props.getProperty(PROP_AUTH_FAILURES) || '0') + 1;
      if (failures >= MAX_AUTH_FAILURES) {
        props.setProperty(PROP_AUTH_FAILURES, String(failures));
        props.setProperty(PROP_LOCKOUT_UNTIL, String(nowMs + LOCKOUT_DURATION_MS));
        appendMetadataLog_(props, actionName, '429_lockout_triggered');
        return jsonResponse({
          ok: false,
          statusCode: 429,
          error: 'Too many failed token attempts. Locked out for 15 minutes.'
        });
      }
      props.setProperty(PROP_AUTH_FAILURES, String(failures));
      appendMetadataLog_(props, actionName, '401_invalid_token');
      return jsonResponse({ ok: false, statusCode: 401, error: 'Unauthorised: invalid token.' });
    }

    // Valid token: reset any prior failure counter/lockout
    if (props.getProperty(PROP_AUTH_FAILURES) || props.getProperty(PROP_LOCKOUT_UNTIL)) {
      props.deleteProperty(PROP_AUTH_FAILURES);
      props.deleteProperty(PROP_LOCKOUT_UNTIL);
    }

    const action = req.action;
    const p = req.payload || {};

    let response;
    switch (action) {
      case 'ping':
        response = okResponse_({
          service: 'Wattle Google Bridge',
          version: BRIDGE_VERSION,
          status: 'ok',
          message: 'Wattle Google Bridge v' + BRIDGE_VERSION + ' ready.',
          timeZone: Session.getScriptTimeZone() || 'Australia/Sydney',
          dailySendsRemaining: getDailySendsRemaining_(props),
          actions: [
            'ping',
            'gmail.listPdfs',
            'gmail.getAttachment',
            'gmail.listRecent',
            'gmail.getMessage',
            'gmail.createDraft',
            'gmail.sendDraft',
            'create_email_draft',
            'confirm_send_draft',
            'search_gmail_summaries',
            'calendar.listEvents',
            'calendar.createEvent',
            'list_upcoming_events',
            'create_calendar_event',
            'list_tasks',
            'drive.listFiles',
            'drive.getFile',
            'drive.saveFile',
            'save_local_chat',
            'contacts.search'
          ]
        });
        break;

      case 'gmail.listPdfs':
        response = okResponse_(gmailListPdfs_(p));
        break;
      case 'gmail.getAttachment':
        response = okResponse_(gmailGetAttachment_(p));
        break;
      case 'gmail.listRecent':
        response = okResponse_(gmailListRecent_(p));
        break;
      case 'search_gmail_summaries':
        response = okResponse_(searchGmailSummaries_(Object.assign({}, req, p)));
        break;
      case 'gmail.getMessage':
        response = okResponse_(gmailGetMessage_(p));
        break;
      case 'gmail.createDraft':
      case 'create_email_draft':
        response = okResponse_(gmailCreateDraft_(Object.assign({}, req, p), props));
        break;
      case 'gmail.sendDraft':
        response = okResponse_(gmailSendDraft_(Object.assign({}, req, p), props, false));
        break;
      case 'confirm_send_draft':
        response = okResponse_(gmailSendDraft_(Object.assign({}, req, p), props, true));
        break;
      case 'calendar.listEvents':
      case 'list_upcoming_events':
        response = okResponse_(calendarListEvents_(Object.assign({}, req, p)));
        break;
      case 'calendar.createEvent':
      case 'create_calendar_event':
        response = okResponse_(calendarCreateEvent_(Object.assign({}, req, p)));
        break;
      case 'list_tasks':
        response = okResponse_(listTasks_(Object.assign({}, req, p)));
        break;
      case 'drive.listFiles':
        response = okResponse_(driveListFiles_(p));
        break;
      case 'drive.getFile':
        response = okResponse_(driveGetFile_(p));
        break;
      case 'drive.saveFile':
        response = okResponse_(driveSaveFile_(p));
        break;
      case 'save_local_chat':
        response = okResponse_(saveLocalChat_(Object.assign({}, req, p)));
        break;
      case 'contacts.search':
        response = okResponse_(contactsSearch_(p));
        break;

      default:
        appendMetadataLog_(props, actionName, 'unknown_action');
        return jsonResponse({ ok: false, error: 'Unknown action: ' + action });
    }
    appendMetadataLog_(props, actionName, 'ok');
    return response;
  } catch (err) {
    try {
      appendMetadataLog_(PropertiesService.getScriptProperties(), actionName, 'error');
    } catch (_) {}
    return jsonResponse({
      ok: false,
      error: err && err.message ? err.message : String(err)
    });
  }
}

/**
 * Optional one-time helper callable from the Apps Script editor to trigger
 * Google OAuth authorisation for the People API (used by contacts.search).
 */
function authorisePeopleApi() {
  if (typeof People === 'undefined' || !People.People) {
    throw new Error('People API advanced service is not enabled.');
  }
  People.People.searchContacts({
    query: 'a',
    readMask: 'names,emailAddresses',
    pageSize: 1
  });
}

/* --- GMAIL --- */

function gmailListPdfs_(p) {
  const limit = Math.min(Math.max(Number(p.limit || p.maxResults) || 20, 1), 50);
  const rawQuery = String(p.query || '').trim();
  let query;
  if (!rawQuery) {
    query = 'has:attachment filename:pdf';
  } else if (/has:attachment/i.test(rawQuery) && /filename:pdf/i.test(rawQuery)) {
    query = rawQuery;
  } else {
    query = 'has:attachment filename:pdf (' + rawQuery + ')';
  }

  const threads = GmailApp.search(query, 0, limit);
  const results = [];

  threads.forEach(function (thread) {
    thread.getMessages().forEach(function (msg) {
      const dateIso = msg.getDate().toISOString();
      msg.getAttachments({ includeInlineImages: false, includeAttachments: true })
        .forEach(function (att, idx) {
          const name = att.getName() || 'document.pdf';
          const mime = (att.getContentType() || '').toLowerCase();
          if (mime.indexOf('pdf') !== -1 || name.toLowerCase().endsWith('.pdf')) {
            results.push({
              messageId: msg.getId(),
              attachmentIndex: idx,
              attachmentId: String(idx),
              fileName: name,
              filename: name,
              name: name,
              mimeType: 'application/pdf',
              sizeBytes: att.getSize(),
              subject: msg.getSubject() || '(No subject)',
              from: msg.getFrom(),
              date: dateIso,
              dateIso: dateIso
            });
          }
        });
    });
  });

  const sliced = results.slice(0, limit);
  return { items: sliced, pdfs: sliced };
}

function gmailGetAttachment_(p) {
  if (!p.messageId) throw new Error('messageId is required.');
  const msg = GmailApp.getMessageById(p.messageId);
  if (!msg) throw new Error('Email message not found.');

  const atts = msg.getAttachments({ includeInlineImages: false, includeAttachments: true });
  const hasIdx = p.attachmentIndex !== undefined && p.attachmentIndex !== null && p.attachmentIndex !== '';
  const hasId = p.attachmentId !== undefined && p.attachmentId !== null && p.attachmentId !== '';
  const rawRef = hasIdx ? p.attachmentIndex : (hasId ? p.attachmentId : 0);

  let att = null;
  const refStr = String(rawRef).trim();
  if (/^\d+$/.test(refStr)) {
    att = atts[Number(refStr)] || null;
  } else {
    // Allow matching by exact attachment filename if a non-numeric ID is supplied
    for (let i = 0; i < atts.length; i++) {
      if ((atts[i].getName() || '').toLowerCase() === refStr.toLowerCase()) {
        att = atts[i];
        break;
      }
    }
  }

  if (!att) throw new Error('Attachment not found at index/id ' + refStr + '.');
  if (att.getSize() > MAX_DOWNLOAD_BYTES) {
    throw new Error('Attachment exceeds the 15 MB mobile transfer limit.');
  }

  const fileName = att.getName() || 'document.pdf';
  return {
    fileName: fileName,
    filename: fileName,
    name: fileName,
    mimeType: att.getContentType() || 'application/pdf',
    sizeBytes: att.getSize(),
    base64: Utilities.base64Encode(att.getBytes())
  };
}

function gmailListRecent_(p) {
  const limit = Math.min(Math.max(Number(p.limit || p.maxResults) || 10, 1), 30);
  const query = p.query || (p.unreadOnly ? 'is:unread in:inbox' : 'in:inbox');
  const wantsBody = p.includeBody === false
    ? false
    : (Boolean(p.includeBody) || isReceiptOrOrderQuery_(query));
  const maxBodyChars = Number(p.maxBodyChars) || DEFAULT_MAX_BODY_CHARS;
  const threads = GmailApp.search(query, 0, limit);

  const items = threads.map(function (thread) {
    const msgs = thread.getMessages();
    const last = msgs[msgs.length - 1];
    const dateIso = last.getDate().toISOString();
    const plainCompact = (last.getPlainBody() || '').replace(/\s+/g, ' ').trim();
    let fullBody = '';
    if (wantsBody) {
      fullBody = extractFullEmailBody_(last, maxBodyChars);
    }

    let snippet = plainCompact.substring(0, 260);
    if (!snippet) {
      const fallbackText = fullBody || htmlToReadableText_(last.getBody() || '');
      snippet = fallbackText.replace(/\s+/g, ' ').trim().substring(0, 260);
    }

    const item = {
      id: last.getId(),
      threadId: thread.getId(),
      messageId: last.getId(),
      subject: thread.getFirstMessageSubject() || '(No subject)',
      from: last.getFrom(),
      date: dateIso,
      dateIso: dateIso,
      unread: thread.isUnread(),
      snippet: snippet
    };

    if (wantsBody) {
      item.body = fullBody;
    }

    return item;
  });

  return { items: items, messages: items };
}

function gmailGetMessage_(p) {
  const messageId = p.messageId || p.id;
  if (!messageId) throw new Error('messageId is required.');
  const msg = GmailApp.getMessageById(messageId);
  if (!msg) throw new Error('Email message not found.');

  const dateIso = msg.getDate().toISOString();
  const maxBodyChars = Number(p.maxBodyChars) || DEFAULT_MAX_BODY_CHARS;
  const body = extractFullEmailBody_(msg, maxBodyChars);

  return {
    id: msg.getId(),
    messageId: msg.getId(),
    threadId: msg.getThread().getId(),
    subject: msg.getSubject() || '(No subject)',
    from: msg.getFrom(),
    to: msg.getTo() || '',
    date: dateIso,
    dateIso: dateIso,
    unread: msg.isUnread(),
    snippet: body.replace(/\s+/g, ' ').trim().substring(0, 260),
    body: body
  };
}

function searchGmailSummaries_(p) {
  const params = Object.assign({}, p, {
    includeBody: p.includeBody === true,
    limit: p.limit || p.maxResults || 15
  });
  return gmailListRecent_(params);
}

function gmailCreateDraft_(p, props) {
  const to = (p.to || '').trim();
  const subject = (p.subject || '').trim();
  const body = p.body || '';
  if (!subject && !body) throw new Error('Subject or body is required for a draft.');

  const options = {};
  if (p.cc) options.cc = p.cc;
  if (p.bcc) options.bcc = p.bcc;
  if (p.htmlBody) options.htmlBody = p.htmlBody;

  const draft = GmailApp.createDraft(to, subject, body, options);
  const draftId = draft.getId();
  if (props) {
    recordKnownDraftId_(props, draftId);
  }
  const preview = body.replace(/\s+/g, ' ').trim().substring(0, 240);
  return {
    id: draftId,
    draftId: draftId,
    to: to,
    subject: subject,
    preview: preview,
    gmailUrl: 'https://mail.google.com/mail/u/0/#drafts'
  };
}

function gmailSendDraft_(p, props, requireConfirmFlag) {
  const draftId = String(p.draftId || '').trim();
  if (!draftId) throw new Error('draftId is required.');
  if (requireConfirmFlag && p.confirmed !== true) {
    throw new Error('Explicit confirmation (confirmed: true) is required before sending.');
  }

  const scriptProps = props || PropertiesService.getScriptProperties();
  if (requireConfirmFlag && !isKnownDraftId_(scriptProps, draftId)) {
    throw new Error('Draft must be created via create_email_draft before sending.');
  }

  const remaining = getDailySendsRemaining_(scriptProps);
  if (remaining <= 0) {
    throw new Error('Daily outbound email cap (' + DAILY_SEND_CAP + '/day) reached. Try again tomorrow.');
  }

  const draft = GmailApp.getDraft(draftId);
  if (!draft) throw new Error('Draft not found.');
  draft.send();
  incrementDailySendCount_(scriptProps);
  removeKnownDraftId_(scriptProps, draftId);

  return {
    sent: true,
    draftId: draftId,
    dailySendsRemaining: getDailySendsRemaining_(scriptProps)
  };
}

function listTasks_(p) {
  const maxResults = Math.min(Math.max(Number(p.limit || p.maxResults) || 25, 1), 100);
  if (typeof Tasks === 'undefined' || !Tasks.Tasks) {
    return {
      items: [],
      tasks: [],
      tasksApiEnabled: false,
      message: 'Google Tasks Advanced Service is not enabled in Apps Script.'
    };
  }
  const listId = p.taskListId || '@default';
  const res = Tasks.Tasks.list(listId, {
    maxResults: maxResults,
    showCompleted: Boolean(p.showCompleted),
    showHidden: false
  });
  const rawItems = (res && res.items) ? res.items : [];
  const items = rawItems.map(function (t) {
    return {
      id: t.id || '',
      title: t.title || '(Untitled task)',
      notes: t.notes || '',
      due: t.due || '',
      status: t.status || 'needsAction',
      completed: t.status === 'completed'
    };
  });
  return {
    items: items,
    tasks: items,
    tasksApiEnabled: true
  };
}

/* --- CALENDAR --- */

function calendarListEvents_(p) {
  const days = Math.min(Math.max(Number(p.days) || 7, 1), 60);
  const now = new Date();
  const startRaw = extractIsoDate_(p.startIso || p.timeMin || p.start);
  const endRaw = extractIsoDate_(p.endIso || p.timeMax || p.end);

  const start = startRaw ? new Date(startRaw) : now;
  if (isNaN(start.getTime())) throw new Error('Invalid start date.');
  const end = endRaw
    ? new Date(endRaw)
    : new Date(start.getTime() + days * 24 * 60 * 60 * 1000);
  if (isNaN(end.getTime())) throw new Error('Invalid end date.');

  const maxResults = Number(p.maxResults || p.limit);
  let events = CalendarApp.getDefaultCalendar().getEvents(start, end);
  if (maxResults > 0) {
    events = events.slice(0, Math.min(maxResults, 250));
  }

  const items = events.map(function (ev) {
    return formatCalendarEvent_(ev);
  });

  return { items: items, events: items };
}

function calendarCreateEvent_(p) {
  const title = String(p.title || p.summary || '').trim();
  const startRaw = extractIsoDate_(p.startIso || p.start);
  const endRaw = extractIsoDate_(p.endIso || p.end);

  if (!title) throw new Error('Event title (or summary) is required.');
  if (!startRaw) throw new Error('startIso (or start) is required.');

  const cal = CalendarApp.getDefaultCalendar();
  const start = new Date(startRaw);
  if (isNaN(start.getTime())) throw new Error('Invalid event start date.');

  const options = {
    description: p.description || '',
    location: p.location || ''
  };

  const isDateOnly = /^\d{4}-\d{2}-\d{2}$/.test(startRaw.trim());
  let ev;
  if (p.allDay || isDateOnly) {
    ev = cal.createAllDayEvent(title, start, options);
  } else {
    const end = endRaw
      ? new Date(endRaw)
      : new Date(start.getTime() + 60 * 60 * 1000);
    if (isNaN(end.getTime())) throw new Error('Invalid event end date.');
    ev = cal.createEvent(title, start, end, options);
  }

  return formatCalendarEvent_(ev);
}

/* --- GOOGLE DRIVE --- */

function driveListFiles_(p) {
  const limit = Math.min(Math.max(Number(p.limit || p.pageSize || p.maxResults) || 30, 1), 100);
  const items = [];
  const rawQuery = String(p.query || '').trim();
  const safeQuery = rawQuery.replace(/\\/g, '\\\\').replace(/'/g, "\\'");
  const sharedOnly = Boolean(p.shared);
  let iter;

  if (sharedOnly) {
    let search = 'trashed = false and sharedWithMe = true';
    if (safeQuery) search += " and title contains '" + safeQuery + "'";
    iter = DriveApp.searchFiles(search);
  } else if (safeQuery) {
    iter = DriveApp.searchFiles("trashed = false and title contains '" + safeQuery + "'");
  } else {
    const folder = getOrCreateFolder_(p.folderId, p.folderPath || DEFAULT_FOLDER_NAME);
    iter = folder.getFiles();
  }

  while (iter.hasNext() && items.length < limit) {
    const f = iter.next();
    const updatedIso = f.getLastUpdated().toISOString();
    items.push({
      id: f.getId(),
      fileId: f.getId(),
      name: f.getName(),
      mimeType: f.getMimeType(),
      sizeBytes: f.getSize(),
      modifiedTime: updatedIso,
      updatedIso: updatedIso,
      shared: sharedOnly,
      url: f.getUrl()
    });
  }

  items.sort(function (a, b) {
    return a.updatedIso < b.updatedIso ? 1 : -1;
  });

  return { items: items, files: items };
}

function driveGetFile_(p) {
  const fileId = p.fileId || p.id;
  if (!fileId) throw new Error('fileId is required.');
  const file = DriveApp.getFileById(fileId);
  const mime = file.getMimeType();
  let blob;
  let outName = file.getName();
  let textContent = null;

  if (mime.indexOf('application/vnd.google-apps.') === 0) {
    // Export plain text / CSV for Google Workspace documents so Iris and WattleWrite can read them directly
    if (mime === 'application/vnd.google-apps.document' || mime === 'application/vnd.google-apps.presentation') {
      try {
        textContent = file.getAs('text/plain').getDataAsString('UTF-8');
      } catch (e) {
        textContent = null;
      }
    } else if (mime === 'application/vnd.google-apps.spreadsheet') {
      try {
        textContent = file.getAs('text/csv').getDataAsString('UTF-8');
      } catch (e) {
        textContent = null;
      }
    }

    blob = file.getAs('application/pdf');
    if (!outName.toLowerCase().endsWith('.pdf')) outName += '.pdf';
  } else {
    if (file.getSize() > MAX_DOWNLOAD_BYTES) {
      throw new Error('File exceeds the 15 MB mobile transfer limit.');
    }
    blob = file.getBlob();
    if (isTextMime_(mime, outName)) {
      textContent = blob.getDataAsString('UTF-8');
    }
  }

  const blobBytes = blob.getBytes();
  if (blobBytes.length > MAX_DOWNLOAD_BYTES) {
    throw new Error('File exceeds the 15 MB mobile transfer limit.');
  }

  const b64 = Utilities.base64Encode(blobBytes);
  const outMime = blob.getContentType() || mime || 'application/octet-stream';
  const result = {
    id: file.getId(),
    fileId: file.getId(),
    name: outName,
    fileName: outName,
    mimeType: outMime,
    originalMimeType: mime,
    sizeBytes: blobBytes.length,
    base64: b64
  };

  if (textContent !== null) {
    result.content = textContent;
    result.text = textContent;
    result.encoding = 'utf-8';
  } else if (/\.docx$/i.test(outName) || mime === 'application/vnd.openxmlformats-officedocument.wordprocessingml.document') {
    result.content = b64;
    result.encoding = 'base64';
  }

  return result;
}

function driveSaveFile_(p) {
  const targetId = p.fileId || p.id || '';
  const requestedName = String(p.fileName || p.name || '').trim();
  if (!requestedName && !targetId) {
    throw new Error('fileName (or name) is required.');
  }

  const hasBase64 = typeof p.base64 === 'string';
  const textPayload = typeof p.textContent === 'string'
    ? p.textContent
    : (typeof p.content === 'string'
      ? p.content
      : (typeof p.html === 'string' ? p.html : null));

  if (!hasBase64 && textPayload === null) {
    throw new Error('Provide base64, textContent, or content.');
  }

  const defaultMime = hasBase64
    ? 'application/octet-stream'
    : (typeof p.textContent !== 'string' && typeof p.content !== 'string' && typeof p.html === 'string'
      ? 'text/html'
      : 'text/plain');
  const mimeType = p.mimeType || defaultMime;

  // Attempt in-place update when fileId is provided
  if (targetId) {
    try {
      const existingFile = DriveApp.getFileById(targetId);
      const existingMime = existingFile.getMimeType();
      const isGoogleNative = existingMime.indexOf('application/vnd.google-apps.') === 0;

      if (!existingFile.isTrashed() && !isGoogleNative) {
        if (!hasBase64 && textPayload !== null) {
          existingFile.setContent(textPayload);
          if (requestedName && existingFile.getName() !== requestedName) {
            existingFile.setName(requestedName);
          }
          return formatSavedDriveFile_(existingFile, true);
        }

        if (hasBase64) {
          const decodedBytes = Utilities.base64Decode(p.base64);
          const finalName = requestedName || existingFile.getName();
          if (isTextMime_(mimeType, finalName)) {
            existingFile.setContent(Utilities.newBlob(decodedBytes, mimeType, finalName).getDataAsString('UTF-8'));
            if (requestedName && existingFile.getName() !== requestedName) {
              existingFile.setName(requestedName);
            }
            return formatSavedDriveFile_(existingFile, true);
          }

          // Binary file update: create replacement in same parent folder and trash previous copy
          const parents = existingFile.getParents();
          const parentFolder = parents.hasNext()
            ? parents.next()
            : getOrCreateFolder_(p.folderId, p.folderPath || DEFAULT_FOLDER_NAME);
          const replacement = parentFolder.createFile(Utilities.newBlob(decodedBytes, mimeType, finalName));
          existingFile.setTrashed(true);
          return formatSavedDriveFile_(replacement, true);
        }
      }
    } catch (updateErr) {
      // Fall through to creating a new file when the prior ID is unavailable or not directly writable
      if (!requestedName) {
        throw updateErr;
      }
    }
  }

  const fileName = requestedName || 'Untitled.txt';
  const folder = getOrCreateFolder_(p.folderId, p.folderPath || DEFAULT_FOLDER_NAME);

  let blob;
  if (hasBase64) {
    blob = Utilities.newBlob(Utilities.base64Decode(p.base64), mimeType, fileName);
  } else {
    blob = Utilities.newBlob(textPayload, mimeType, fileName);
  }

  if (p.overwrite) {
    const existing = folder.getFilesByName(fileName);
    while (existing.hasNext()) {
      existing.next().setTrashed(true);
    }
  }

  const created = folder.createFile(blob);
  return formatSavedDriveFile_(created, false);
}

/**
 * Idempotently save or update a local Iris chat Markdown export in Drive
 * under Apps/Iris/Local Chats (or a specified targetFolder).
 */
function saveLocalChat_(p) {
  const chatId = String(p.chatId || '').trim();
  if (!chatId) {
    throw new Error('chatId is required.');
  }

  const markdown = typeof p.markdown === 'string'
    ? p.markdown
    : (typeof p.content === 'string' ? p.content : null);
  if (markdown === null) {
    throw new Error('markdown content is required.');
  }

  const rawFolder = String(p.targetFolder || p.folderPath || 'Apps/Iris/Local Chats').trim();
  const folderParts = rawFolder
    .split('/')
    .map(function (s) { return s.trim(); })
    .filter(Boolean);
  const folderPath = folderParts.length ? folderParts.join('/') : 'Apps/Iris/Local Chats';
  const folder = getOrCreateFolder_(p.folderId, folderPath);

  const fileName = buildLocalChatFileName_(p.updatedAt, p.title, chatId);
  const marker = 'iris-chat-id:' + chatId;
  const shortId = sanitizeChatShortId_(chatId);
  const suffix = '_' + shortId + '.md';

  let existingFile = null;
  const files = folder.getFiles();
  while (files.hasNext()) {
    const candidate = files.next();
    if (candidate.isTrashed()) continue;
    const desc = String(candidate.getDescription() || '');
    const hasMarker = desc.split('\n').indexOf(marker) !== -1;
    if (hasMarker || candidate.getName().endsWith(suffix)) {
      existingFile = candidate;
      break;
    }
  }

  if (existingFile) {
    existingFile.setContent(markdown);
    if (existingFile.getName() !== fileName) {
      existingFile.setName(fileName);
    }
    const existingDesc = String(existingFile.getDescription() || '');
    if (existingDesc.split('\n').indexOf(marker) === -1) {
      existingFile.setDescription(existingDesc ? existingDesc + '\n' + marker : marker);
    }
    return Object.assign(formatSavedDriveFile_(existingFile, true), {
      folderPath: folderPath,
      chatId: chatId
    });
  }

  const blob = Utilities.newBlob(markdown, 'text/markdown', fileName);
  const created = folder.createFile(blob);
  created.setDescription(marker);
  return Object.assign(formatSavedDriveFile_(created, false), {
    folderPath: folderPath,
    chatId: chatId
  });
}

function sanitizeChatShortId_(chatId) {
  const cleaned = String(chatId || '').replace(/[^a-zA-Z0-9]/g, '').toLowerCase();
  return (cleaned || 'chat').slice(0, 8);
}

function buildLocalChatFileName_(updatedAt, title, chatId) {
  const tz = Session.getScriptTimeZone() || 'Australia/Sydney';
  let date = new Date();
  if (typeof updatedAt === 'number' && isFinite(updatedAt) && updatedAt > 0) {
    date = new Date(updatedAt < 1e12 ? updatedAt * 1000 : updatedAt);
  } else if (typeof updatedAt === 'string' && updatedAt.trim()) {
    const numeric = Number(updatedAt.trim());
    if (isFinite(numeric) && numeric > 0) {
      date = new Date(numeric < 1e12 ? numeric * 1000 : numeric);
    } else {
      const parsed = new Date(updatedAt.trim());
      if (!isNaN(parsed.getTime())) {
        date = parsed;
      }
    }
  }
  const datePart = Utilities.formatDate(date, tz, 'yyyy-MM-dd');

  const safeTitle = String(title || '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 40)
    .replace(/-+$/g, '') || 'iris-chat';

  const shortId = sanitizeChatShortId_(chatId);
  return datePart + '_' + safeTitle + '_' + shortId + '.md';
}

/* --- CONTACTS --- */

function contactsSearch_(p) {
  const query = String(p.query || p.q || p.name || '').trim();
  const limit = Math.min(Math.max(Number(p.limit || p.maxResults || p.pageSize) || 10, 1), 30);
  if (!query) {
    return { items: [], contacts: [] };
  }

  const seen = {};
  const items = [];

  function pushContact_(name, email, resourceName) {
    const cleanEmail = String(email || '').trim();
    const cleanName = String(name || '').trim();
    if (!cleanEmail && !cleanName) return;
    const key = (cleanEmail || cleanName).toLowerCase();
    if (seen[key]) return;
    seen[key] = true;
    items.push({
      name: cleanName,
      displayName: cleanName,
      email: cleanEmail,
      emails: cleanEmail ? [cleanEmail] : [],
      resourceName: resourceName || ''
    });
  }

  try {
    const peopleSvc = typeof People !== 'undefined' ? People : null;
    if (peopleSvc && peopleSvc.People && typeof peopleSvc.People.searchContacts === 'function') {
      const resp = peopleSvc.People.searchContacts({
        query: query,
        readMask: 'names,emailAddresses',
        pageSize: limit
      });
      const results = (resp && resp.results) || [];
      results.forEach(function (entry) {
        const person = entry && entry.person;
        if (!person) return;
        const displayName = (person.names && person.names[0] && person.names[0].displayName) || '';
        const emails = person.emailAddresses || [];
        if (emails.length) {
          emails.forEach(function (em) {
            pushContact_(displayName, em.value, person.resourceName);
          });
        } else {
          pushContact_(displayName, '', person.resourceName);
        }
      });
    }

    // Optionally also check Other Contacts (people emailed previously)
    if (items.length < limit && peopleSvc && peopleSvc.OtherContacts && typeof peopleSvc.OtherContacts.search === 'function') {
      try {
        const otherResp = peopleSvc.OtherContacts.search({
          query: query,
          readMask: 'names,emailAddresses',
          pageSize: limit
        });
        const otherResults = (otherResp && otherResp.results) || [];
        otherResults.forEach(function (entry) {
          const person = entry && entry.person;
          if (!person) return;
          const displayName = (person.names && person.names[0] && person.names[0].displayName) || '';
          const emails = person.emailAddresses || [];
          emails.forEach(function (em) {
            pushContact_(displayName, em.value, person.resourceName);
          });
        });
      } catch (otherErr) {
        // Ignore if contacts.other.readonly scope is not granted
      }
    }
  } catch (err) {
    // Missing Contacts/People permissions or disabled service: return empty list gracefully
    return {
      items: [],
      contacts: [],
      note: 'Contacts search unavailable until People API is authorised in script.google.com.'
    };
  }

  const sliced = items.slice(0, limit);
  return { items: sliced, contacts: sliced };
}

/* --- EMAIL EXTRACTION HELPERS --- */

function isReceiptOrOrderQuery_(query) {
  return /\b(woolworths|coles|aldi|iga|receipt|order|invoice|specials|catalogue|delivery|grocer(?:y|ies)|savings\s*picked)\b/i.test(String(query || ''));
}

function extractFullEmailBody_(msg, maxChars) {
  const limit = Math.min(Math.max(Number(maxChars) || DEFAULT_MAX_BODY_CHARS, 500), 100000);
  const plainRaw = msg.getPlainBody() || '';
  const htmlRaw = msg.getBody() || '';

  const plainText = normalisePlainBody_(plainRaw);
  const hasTable = /<table\b/i.test(htmlRaw);
  const htmlSignificantlyLonger = htmlRaw.length > Math.max(plainText.length * 1.5, plainText.length + 500);

  if (htmlRaw && (plainText.length < 300 || (hasTable && htmlSignificantlyLonger))) {
    const htmlText = htmlToReadableText_(htmlRaw);
    if (htmlText && (plainText.length < 300 || htmlText.length >= plainText.length * 0.7)) {
      return htmlText.slice(0, limit);
    }
  }

  return (plainText || htmlToReadableText_(htmlRaw)).slice(0, limit);
}

function normalisePlainBody_(text) {
  return String(text || '')
    .replace(/\r\n?/g, '\n')
    .split('\n')
    .map(function (line) {
      return line.replace(/[ \t\u00A0]+/g, ' ').trim();
    })
    .join('\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}

function htmlToReadableText_(html) {
  let s = String(html || '');
  if (!s) return '';

  // Remove non-visible blocks before converting structure
  s = s.replace(/<head\b[^>]*>[\s\S]*?<\/head>/gi, '');
  s = s.replace(/<style\b[^>]*>[\s\S]*?<\/style>/gi, '');
  s = s.replace(/<script\b[^>]*>[\s\S]*?<\/script>/gi, '');
  s = s.replace(/<!--[\s\S]*?-->/g, '');

  // Preserve table columns with " | " and block/row boundaries with newlines
  s = s.replace(/<\/t[dh]\s*>/gi, ' | ');
  s = s.replace(/<br\s*\/?>/gi, '\n');
  s = s.replace(/<\/(?:tr|p|div|li|h[1-6]|table|section|article|blockquote)\s*>/gi, '\n');

  // Strip remaining tags
  s = s.replace(/<[^>]+>/g, '');

  // Decode basic named and numeric HTML entities in a single pass
  s = decodeHtmlEntities_(s);

  // Clean up whitespace and collapse empty/nested layout-table separators
  const lines = s.replace(/\r\n?/g, '\n').split('\n');
  const cleaned = [];
  for (let i = 0; i < lines.length; i++) {
    let line = lines[i]
      .replace(/[ \t\u00A0]+/g, ' ')
      .replace(/(?:\s*\|\s*)+/g, ' | ')
      .replace(/^\s*\|\s*|\s*\|\s*$/g, '')
      .trim();
    if (line) cleaned.push(line);
  }

  return cleaned.join('\n');
}

function decodeHtmlEntities_(text) {
  const named = {
    nbsp: ' ',
    amp: '&',
    lt: '<',
    gt: '>',
    quot: '"',
    apos: "'",
    ndash: '\u2013',
    mdash: '\u2014',
    bull: '\u2022',
    copy: '\u00A9',
    reg: '\u00AE',
    trade: '\u2122',
    euro: '\u20AC',
    pound: '\u00A3'
  };

  return String(text || '').replace(/&(#x?[0-9a-fA-F]+|[a-zA-Z]+);/g, function (match, code) {
    if (code.charAt(0) === '#') {
      const isHex = code.charAt(1) === 'x' || code.charAt(1) === 'X';
      const num = parseInt(isHex ? code.slice(2) : code.slice(1), isHex ? 16 : 10);
      if (!isNaN(num) && num >= 0 && num <= 0x10FFFF) {
        try {
          return String.fromCodePoint(num);
        } catch (e) {
          return match;
        }
      }
      return match;
    }
    const lower = code.toLowerCase();
    return Object.prototype.hasOwnProperty.call(named, lower) ? named[lower] : match;
  });
}

/* --- GENERAL HELPERS --- */

function extractIsoDate_(val) {
  if (!val) return '';
  if (typeof val === 'string') return val;
  if (typeof val === 'object') return val.dateTime || val.date || '';
  return String(val);
}

function formatDateYmd_(date) {
  const tz = Session.getScriptTimeZone() || 'Australia/Sydney';
  return Utilities.formatDate(date, tz, 'yyyy-MM-dd');
}

function formatCalendarEvent_(ev) {
  const startTime = ev.getStartTime();
  const endTime = ev.getEndTime();
  const startIso = startTime.toISOString();
  const endIso = endTime.toISOString();
  const isAllDay = ev.isAllDayEvent();
  const title = ev.getTitle();

  return {
    id: ev.getId(),
    title: title,
    summary: title,
    startIso: startIso,
    endIso: endIso,
    start: isAllDay ? { date: formatDateYmd_(startTime) } : { dateTime: startIso },
    end: isAllDay ? { date: formatDateYmd_(endTime) } : { dateTime: endIso },
    allDay: isAllDay,
    location: ev.getLocation() || '',
    description: ev.getDescription() || ''
  };
}

function isTextMime_(mimeType, fileName) {
  const mime = String(mimeType || '').toLowerCase();
  const name = String(fileName || '').toLowerCase();
  if (mime.indexOf('text/') === 0) return true;
  if (
    mime === 'application/json' ||
    mime === 'application/xml' ||
    mime === 'application/javascript' ||
    mime === 'application/x-javascript' ||
    mime === 'application/csv'
  ) {
    return true;
  }
  return /\.(txt|md|markdown|csv|tsv|json|xml|html?|css|js|ts|yaml|yml|log|ics)$/i.test(name);
}

function formatSavedDriveFile_(file, updatedInPlace) {
  const updatedIso = file.getLastUpdated().toISOString();
  return {
    saved: true,
    id: file.getId(),
    fileId: file.getId(),
    name: file.getName(),
    fileName: file.getName(),
    mimeType: file.getMimeType(),
    sizeBytes: file.getSize(),
    updated: Boolean(updatedInPlace),
    modifiedTime: updatedIso,
    updatedIso: updatedIso,
    url: file.getUrl()
  };
}

function getOrCreateFolder_(folderId, folderPath) {
  if (folderId) return DriveApp.getFolderById(folderId);
  const parts = String(folderPath || DEFAULT_FOLDER_NAME)
    .split('/')
    .map(function (s) { return s.trim(); })
    .filter(Boolean);

  let current = DriveApp.getRootFolder();
  parts.forEach(function (part) {
    const found = current.getFoldersByName(part);
    current = found.hasNext() ? found.next() : current.createFolder(part);
  });
  return current;
}

function getDailySendKey_() {
  return PROP_SEND_CAP_PREFIX + formatDateYmd_(new Date());
}

function getDailySendsRemaining_(props) {
  const count = Number(props.getProperty(getDailySendKey_()) || '0');
  return Math.max(0, DAILY_SEND_CAP - count);
}

function incrementDailySendCount_(props) {
  const key = getDailySendKey_();
  const count = Number(props.getProperty(key) || '0') + 1;
  props.setProperty(key, String(count));
}

function recordKnownDraftId_(props, draftId) {
  let list = [];
  try {
    list = JSON.parse(props.getProperty(PROP_DRAFT_IDS) || '[]');
    if (!Array.isArray(list)) list = [];
  } catch (_) {
    list = [];
  }
  if (list.indexOf(draftId) === -1) {
    list.push(draftId);
  }
  if (list.length > 50) {
    list = list.slice(list.length - 50);
  }
  props.setProperty(PROP_DRAFT_IDS, JSON.stringify(list));
}

function isKnownDraftId_(props, draftId) {
  try {
    const list = JSON.parse(props.getProperty(PROP_DRAFT_IDS) || '[]');
    return Array.isArray(list) && list.indexOf(draftId) !== -1;
  } catch (_) {
    return false;
  }
}

function removeKnownDraftId_(props, draftId) {
  try {
    const list = JSON.parse(props.getProperty(PROP_DRAFT_IDS) || '[]');
    if (Array.isArray(list)) {
      const next = list.filter(function (id) { return id !== draftId; });
      props.setProperty(PROP_DRAFT_IDS, JSON.stringify(next));
    }
  } catch (_) {}
}

function appendMetadataLog_(props, action, status) {
  let entries = [];
  try {
    entries = JSON.parse(props.getProperty(PROP_METADATA_LOG) || '[]');
    if (!Array.isArray(entries)) entries = [];
  } catch (_) {
    entries = [];
  }
  entries.push({
    timestamp: new Date().toISOString(),
    action: String(action || 'unknown'),
    status: String(status || 'ok')
  });
  if (entries.length > METADATA_LOG_MAX_ENTRIES) {
    entries = entries.slice(entries.length - METADATA_LOG_MAX_ENTRIES);
  }
  props.setProperty(PROP_METADATA_LOG, JSON.stringify(entries));
}

function okResponse_(data) {
  const payload = Object.assign({ ok: true }, data, { ok: true, data: data });
  return jsonResponse(payload);
}

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}