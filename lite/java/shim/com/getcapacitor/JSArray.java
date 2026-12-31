package com.getcapacitor;

import org.json.JSONArray;
import org.json.JSONException;

public class JSArray extends JSONArray {
    public JSArray() { }

    public JSArray(String json) throws JSONException { super(json); }
}
