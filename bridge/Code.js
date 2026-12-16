/**
 * Wattle Google Bridge v1.0.0
 * Unified $0 backend for FileWorks, Iris, WattleWrite, and CineVault.
 */

const BRIDGE_VERSION = '1.0.0';
const DEFAULT_FOLDER_NAME = 'Wattle Suite';
const MAX_DOWNLOAD_BYTES = 15 * 1024 * 1024; // 15 MB mobile-safe limit

function doGet() {
  return jsonResponse({
    ok: true,
    service: 'Wattle Google Bridge',
    version: BRIDGE_VERSION,
    timeZone: Session.getScriptTimeZone() || 'Australia/Sydney'
  });
}

function doPost(e) {
  try {
    if (!e || !e.postData || !e.postData.contents) {
      return jsonResponse({ ok: false, error: 'Empty request body.' });
    }

    const req = JSON.parse(e.postData.contents);
    const expectedToken = PropertiesService.getScriptProperties().getProperty('BRIDGE_TOKEN');

    if (!expectedToken) {
      return jsonResponse({
        ok: false,
        error: 'BRIDGE_TOKEN is not set in Script Properties.'
      });
    }

    if (!req.token || req.token !== expectedToken) {
      return jsonResponse({ ok: false, error: 'Unauthorised: invalid token.' });
    }

    const action = req.action;
    const p = req.payload || {};

    switch (action) {
      case 'ping':
        return jsonResponse({
          ok: true,
          service: 'Wattle Google Bridge',
          version: BRIDGE_VERSION,
          timeZone: Session.getScriptTimeZone() || 'Australia/Sydney',
          actions: [
            'ping',
            'gmail.listPdfs',
            'gmail.getAttachment',
            'gmail.listRecent',
            'gmail.createDraft',
            'gmail.sendDraft',
            'calendar.listEvents',
            'calendar.createEvent',
            'drive.listFiles',
            'drive.getFile',
            'drive.saveFile'
          ]
        });

      case 'gmail.listPdfs':
        return jsonResponse({ ok: true, data: gmailListPdfs_(p) });
      case 'gmail.getAttachment':
        return jsonResponse({ ok: true, data: gmailGetAttachment_(p) });
      case 'gmail.listRecent':
        return jsonResponse({ ok: true, data: gmailListRecent_(p) });
      case 'gmail.createDraft':
        return jsonResponse({ ok: true, data: gmailCreateDraft_(p) });
      case 'gmail.sendDraft':
        return jsonResponse({ ok: true, data: gmailSendDraft_(p) });
      case 'calendar.listEvents':
        return jsonResponse({ ok: true, data: calendarListEvents_(p) });
      case 'calendar.createEvent':
        return jsonResponse({ ok: true, data: calendarCreateEvent_(p) });
      case 'drive.listFiles':
        return jsonResponse({ ok: true, data: driveListFiles_(p) });
      case 'drive.getFile':
        return jsonResponse({ ok: true, data: driveGetFile_(p) });
      case 'drive.saveFile':
        return jsonResponse({ ok: true, data: driveSaveFile_(p) });

      default:
        return jsonResponse({ ok: false, error: 'Unknown action: ' + action });
    }
  } catch (err) {
    return jsonResponse({
      ok: false,
      error: err && err.message ? err.message : String(err)
    });
  }
}

/* --- GMAIL --- */

function gmailListPdfs_(p) {
  const limit = Math.min(Number(p.limit) || 20, 50);
  const query = p.query
    ? 'has:attachment filename:pdf (' + p.query + ')'
    : 'has:attachment filename:pdf';

  const threads = GmailApp.search(query, 0, limit);
  const results = [];

  threads.forEach(function (thread) {
    thread.getMessages().forEach(function (msg) {
      msg.getAttachments({ includeInlineImages: false, includeAttachments: true })
        .forEach(function (att, idx) {
          const name = att.getName() || 'document.pdf';
          const mime = (att.getContentType() || '').toLowerCase();
          if (mime.indexOf('pdf') !== -1 || name.toLowerCase().endsWith('.pdf')) {
            results.push({
              messageId: msg.getId(),
              attachmentIndex: idx,
              fileName: name,
              mimeType: 'application/pdf',
              sizeBytes: att.getSize(),
              subject: msg.getSubject() || '(No subject)',
              from: msg.getFrom(),
              dateIso: msg.getDate().toISOString()
            });
          }
        });
    });
  });

  return { items: results.slice(0, limit) };
}

function gmailGetAttachment_(p) {
  if (!p.messageId) throw new Error('messageId is required.');
  const idx = Number(p.attachmentIndex) || 0;
  const msg = GmailApp.getMessageById(p.messageId);
  if (!msg) throw new Error('Email message not found.');

  const att = msg.getAttachments({ includeInlineImages: false, includeAttachments: true })[idx];
  if (!att) throw new Error('Attachment not found at index ' + idx + '.');
  if (att.getSize() > MAX_DOWNLOAD_BYTES) {
    throw new Error('Attachment exceeds the 15 MB mobile transfer limit.');
  }

  return {
    fileName: att.getName(),
    mimeType: att.getContentType() || 'application/pdf',
    sizeBytes: att.getSize(),
    base64: Utilities.base64Encode(att.getBytes())
  };
}

function gmailListRecent_(p) {
  const limit = Math.min(Number(p.limit) || 10, 30);
  const query = p.query || (p.unreadOnly ? 'is:unread in:inbox' : 'in:inbox');
  const threads = GmailApp.search(query, 0, limit);

  const items = threads.map(function (thread) {
    const msgs = thread.getMessages();
    const last = msgs[msgs.length - 1];
    const plain = (last.getPlainBody() || '').replace(/\s+/g, ' ').trim();
    return {
      threadId: thread.getId(),
      messageId: last.getId(),
      subject: thread.getFirstMessageSubject() || '(No subject)',
      from: last.getFrom(),
      dateIso: last.getDate().toISOString(),
      unread: thread.isUnread(),
      snippet: plain.substring(0, 260)
    };
  });

  return { items: items };
}

function gmailCreateDraft_(p) {
  const to = (p.to || '').trim();
  const subject = (p.subject || '').trim();
  const body = p.body || '';
  if (!subject && !body) throw new Error('Subject or body is required for a draft.');

  const options = {};
  if (p.cc) options.cc = p.cc;
  if (p.bcc) options.bcc = p.bcc;
  if (p.htmlBody) options.htmlBody = p.htmlBody;

  const draft = GmailApp.createDraft(to, subject, body, options);
  return {
    draftId: draft.getId(),
    to: to,
    subject: subject,
    gmailUrl: 'https://mail.google.com/mail/u/0/#drafts'
  };
}

function gmailSendDraft_(p) {
  if (!p.draftId) throw new Error('draftId is required.');
  const draft = GmailApp.getDraft(p.draftId);
  if (!draft) throw new Error('Draft not found.');
  draft.send();
  return { sent: true, draftId: p.draftId };
}

/* --- CALENDAR --- */

function calendarListEvents_(p) {
  const days = Math.min(Math.max(Number(p.days) || 7, 1), 60);
  const now = new Date();
  const start = p.startIso ? new Date(p.startIso) : now;
  const end = p.endIso
    ? new Date(p.endIso)
    : new Date(start.getTime() + days * 24 * 60 * 60 * 1000);

  const events = CalendarApp.getDefaultCalendar().getEvents(start, end);
  return {
    items: events.map(function (ev) {
      return {
        id: ev.getId(),
        title: ev.getTitle(),
        startIso: ev.getStartTime().toISOString(),
        endIso: ev.getEndTime().toISOString(),
        allDay: ev.isAllDayEvent(),
        location: ev.getLocation() || '',
        description: ev.getDescription() || ''
      };
    })
  };
}

function calendarCreateEvent_(p) {
  if (!p.title) throw new Error('Event title is required.');
  if (!p.startIso) throw new Error('startIso is required.');

  const cal = CalendarApp.getDefaultCalendar();
  const start = new Date(p.startIso);
  const options = {
    description: p.description || '',
    location: p.location || ''
  };

  let ev;
  if (p.allDay) {
    ev = cal.createAllDayEvent(p.title, start, options);
  } else {
    const end = p.endIso
      ? new Date(p.endIso)
      : new Date(start.getTime() + 60 * 60 * 1000);
    ev = cal.createEvent(p.title, start, end, options);
  }

  return {
    id: ev.getId(),
    title: ev.getTitle(),
    startIso: ev.getStartTime().toISOString(),
    endIso: ev.getEndTime().toISOString(),
    allDay: ev.isAllDayEvent()
  };
}

/* --- GOOGLE DRIVE --- */

function driveListFiles_(p) {
  const limit = Math.min(Number(p.limit) || 30, 100);
  const items = [];
  let iter;

  if (p.query) {
    const safeQuery = String(p.query).replace(/'/g, "\\'");
    iter = DriveApp.searchFiles("trashed = false and title contains '" + safeQuery + "'");
  } else {
    const folder = getOrCreateFolder_(p.folderId, p.folderPath || DEFAULT_FOLDER_NAME);
    iter = folder.getFiles();
  }

  while (iter.hasNext() && items.length < limit) {
    const f = iter.next();
    items.push({
      id: f.getId(),
      name: f.getName(),
      mimeType: f.getMimeType(),
      sizeBytes: f.getSize(),
      updatedIso: f.getLastUpdated().toISOString(),
      url: f.getUrl()
    });
  }

  items.sort(function (a, b) {
    return a.updatedIso < b.updatedIso ? 1 : -1;
  });

  return { items: items };
}

function driveGetFile_(p) {
  if (!p.fileId) throw new Error('fileId is required.');
  const file = DriveApp.getFileById(p.fileId);
  const mime = file.getMimeType();
  let blob;
  let outName = file.getName();

  if (mime.indexOf('application/vnd.google-apps.') === 0) {
    blob = file.getAs('application/pdf');
    if (!outName.toLowerCase().endsWith('.pdf')) outName += '.pdf';
  } else {
    if (file.getSize() > MAX_DOWNLOAD_BYTES) {
      throw new Error('File exceeds the 15 MB mobile transfer limit.');
    }
    blob = file.getBlob();
  }

  return {
    id: file.getId(),
    fileName: outName,
    mimeType: blob.getContentType(),
    sizeBytes: blob.getBytes().length,
    base64: Utilities.base64Encode(blob.getBytes())
  };
}

function driveSaveFile_(p) {
  if (!p.fileName) throw new Error('fileName is required.');
  const folder = getOrCreateFolder_(p.folderId, p.folderPath || DEFAULT_FOLDER_NAME);
  const mimeType = p.mimeType || 'application/octet-stream';

  let blob;
  if (p.base64) {
    blob = Utilities.newBlob(Utilities.base64Decode(p.base64), mimeType, p.fileName);
  } else if (typeof p.textContent === 'string') {
    blob = Utilities.newBlob(p.textContent, mimeType || 'text/plain', p.fileName);
  } else {
    throw new Error('Provide either base64 or textContent.');
  }

  if (p.overwrite) {
    const existing = folder.getFilesByName(p.fileName);
    while (existing.hasNext()) {
      existing.next().setTrashed(true);
    }
  }

  const created = folder.createFile(blob);
  return {
    id: created.getId(),
    name: created.getName(),
    mimeType: created.getMimeType(),
    sizeBytes: created.getSize(),
    url: created.getUrl()
  };
}

/* --- HELPERS --- */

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

function jsonResponse(obj) {
  return ContentService
    .createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}