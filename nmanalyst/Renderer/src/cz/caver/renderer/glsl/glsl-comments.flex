package cz.caver.renderer.glsl;

%%

%public
%class GLSLCommentsLexer

%unicode
%char

%int

%{

  public static final int COMMENT = 0;

  private int start;
  private int end;

  /**
   * Constructor. This must be here because JFlex does not generate a
   * no-parameter constructor.
   */
  public GLSLCommentsLexer() {
      super();
  }

  public int getStart() {
      return start;
  }

  public int getEnd() {
      return end;
  }

%}

STRING     = \"[^\"\n]*\"
WHITESPACE = [\t\r\n ]
NEWLINE    = \r|\n|\r\n
COMMENT    = \/\/[^\n\\]*(\\+[^\\][^\n\\]*)*{NEWLINE}
MLC        = \/\*[^*]*\*(([^*/][^*]*)*\*)*\/

%%

<YYINITIAL> {

{STRING}                        { /* Ignore strings */ }
{COMMENT}                       { start = yychar; end = start + yytext().length(); return COMMENT; }
{MLC}                           { start = yychar; end = start + yytext().length(); return COMMENT; }
{WHITESPACE}+                   { /* Ignore whitespace */ }
.                               { /* Ignore code */ }

}
