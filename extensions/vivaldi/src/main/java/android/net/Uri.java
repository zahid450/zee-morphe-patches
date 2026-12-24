package android.net;
import java.util.*;
public class Uri {
 public static Uri parse(String s){return null;}
 public static String decode(String s){return null;}
 public String getHost(){return null;} public String getQuery(){return null;} public String getFragment(){return null;}
 public Set<String> getQueryParameterNames(){return null;} public List<String> getQueryParameters(String k){return null;}
 public Builder buildUpon(){return null;}
 public static class Builder{ public Builder clearQuery(){return this;} public Builder appendQueryParameter(String k,String v){return this;} public Builder fragment(String f){return this;} public Uri build(){return null;} }
}
