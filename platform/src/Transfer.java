package au.iris.listen;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
public class Transfer extends ContentProvider {
 public boolean onCreate(){return true;}
 File path(Uri u){if(u.getPathSegments().size()!=2||!u.getPathSegments().get(0).matches("[0-9a-f-]{36}"))throw new IllegalArgumentException();return new File(getContext().getCacheDir(),u.getPathSegments().get(0));}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{if(!mode.equals("r"))throw new FileNotFoundException();return ParcelFileDescriptor.open(path(u),ParcelFileDescriptor.MODE_READ_ONLY);}
 public Cursor query(Uri u,String[] proj,String s,String[] a,String sort){MatrixCursor c=new MatrixCursor(new String[]{"_display_name","_size"});c.addRow(new Object[]{u.getLastPathSegment(),path(u).length()});return c;}
 public String getType(Uri u){String n=u.getLastPathSegment();String t=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.substring(n.lastIndexOf('.')+1).toLowerCase());return t==null?"application/octet-stream":t;}
 public Uri insert(Uri u,ContentValues v){return null;}public int delete(Uri u,String s,String[] a){return 0;}public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
}
