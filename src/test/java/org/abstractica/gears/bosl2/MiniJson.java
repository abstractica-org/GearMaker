package org.abstractica.gears.bosl2;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A small JSON reader for the test corpus: objects, arrays, numbers, strings, booleans, null. */
final class MiniJson
{
	private final String s;
	private int i;

	private MiniJson(String s)
	{
		this.s = s;
	}

	static Object parse(String text)
	{
		MiniJson p = new MiniJson(text);
		Object v = p.value();
		p.ws();
		if (p.i != p.s.length())
		{
			throw new IllegalArgumentException("trailing data at " + p.i);
		}
		return v;
	}

	private void ws()
	{
		while (i < s.length() && Character.isWhitespace(s.charAt(i)))
		{
			i++;
		}
	}

	private Object value()
	{
		ws();
		char c = s.charAt(i);
		switch (c)
		{
			case '{':
				return object();
			case '[':
				return array();
			case '"':
				return string();
			case 't':
				expect("true");
				return Boolean.TRUE;
			case 'f':
				expect("false");
				return Boolean.FALSE;
			case 'n':
				expect("null");
				return null;
			default:
				return number();
		}
	}

	private void expect(String word)
	{
		if (!s.startsWith(word, i))
		{
			throw new IllegalArgumentException("expected " + word + " at " + i);
		}
		i += word.length();
	}

	private Map<String, Object> object()
	{
		Map<String, Object> m = new LinkedHashMap<>();
		i++;
		ws();
		if (s.charAt(i) == '}')
		{
			i++;
			return m;
		}
		while (true)
		{
			ws();
			String k = string();
			ws();
			expect(":");
			m.put(k, value());
			ws();
			char c = s.charAt(i++);
			if (c == '}')
			{
				return m;
			}
			if (c != ',')
			{
				throw new IllegalArgumentException("expected , or } at " + (i - 1));
			}
		}
	}

	private List<Object> array()
	{
		List<Object> a = new ArrayList<>();
		i++;
		ws();
		if (s.charAt(i) == ']')
		{
			i++;
			return a;
		}
		while (true)
		{
			a.add(value());
			ws();
			char c = s.charAt(i++);
			if (c == ']')
			{
				return a;
			}
			if (c != ',')
			{
				throw new IllegalArgumentException("expected , or ] at " + (i - 1));
			}
		}
	}

	private String string()
	{
		expect("\"");
		StringBuilder b = new StringBuilder();
		while (true)
		{
			char c = s.charAt(i++);
			if (c == '"')
			{
				return b.toString();
			}
			if (c == '\\')
			{
				char e = s.charAt(i++);
				switch (e)
				{
					case 'n' -> b.append('\n');
					case 't' -> b.append('\t');
					case 'u' ->
					{
						b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
						i += 4;
					}
					default -> b.append(e);
				}
			}
			else
			{
				b.append(c);
			}
		}
	}

	private Double number()
	{
		int start = i;
		while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0)
		{
			i++;
		}
		return Double.parseDouble(s.substring(start, i));
	}
}
