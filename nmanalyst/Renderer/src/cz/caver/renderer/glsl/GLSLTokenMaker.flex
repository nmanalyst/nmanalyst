package cz.caver.renderer.glsl;

import java.io.*;
import javax.swing.text.Segment;

import org.fife.ui.rsyntaxtextarea.*;
%%

%public
%class GLSLTokenMaker
%extends AbstractJFlexCTokenMaker
%unicode
%type org.fife.ui.rsyntaxtextarea.Token


%{


  /**
   * Constructor.  This must be here because JFlex does not generate a
   * no-parameter constructor.
   */
  public GLSLTokenMaker() {
  	super();
  }
  
  
  /**
   * Adds the token specified to the current linked list of tokens.
   *
   * @param tokenType The token's type.
   * @see #addToken(int, int, int)
   */
  private void addHyperlinkToken(int start, int end, int tokenType) {
  	int so = start + offsetShift;
  	addToken(zzBuffer, start,end, tokenType, so, true);
  }
  
  
  /**
   * Adds the token specified to the current linked list of tokens.
   *
   * @param tokenType The token's type.
   */
  private void addToken(int tokenType) {
  	addToken(zzStartRead, zzMarkedPos-1, tokenType);
  }
  
  
  /**
   * Adds the token specified to the current linked list of tokens.
   *
   * @param tokenType The token's type.
   */
  private void addToken(int start, int end, int tokenType) {
  	int so = start + offsetShift;
  	addToken(zzBuffer, start,end, tokenType, so);
  }
  
  
  /**
   * Adds the token specified to the current linked list of tokens.
   *
   * @param array The character array.
   * @param start The starting offset in the array.
   * @param end The ending offset in the array.
   * @param tokenType The token's type.
   * @param startOffset The offset in the document at which this token
   *                    occurs.
   */
  public void addToken(char[] array, int start, int end, int tokenType, int startOffset) {
  	super.addToken(array, start,end, tokenType, startOffset);
  	zzStartRead = zzMarkedPos;
  }
  
  
  /**
   * Returns the text to place at the beginning and end of a
   * line to "comment" it in a this programming language.
   *
   * @return The start and end strings to add to a line to "comment"
   *         it out.
   */
  public String[] getLineCommentStartAndEnd() {
  	return new String[] { "//", null };
  }
  
  
  /**
   * Returns the first token in the linked list of tokens generated
   * from <code>text</code>.  This method must be implemented by
   * subclasses so they can correctly implement syntax highlighting.
   *
   * @param text The text from which to get tokens.
   * @param initialTokenType The token type we should start with.
   * @param startOffset The offset into the document at which
   *                    <code>text</code> starts.
   * @return The first <code>Token</code> in a linked list representing
   *         the syntax highlighted text.
   */
  public Token getTokenList(Segment text, int initialTokenType, int startOffset) {
  
  	resetTokenList();
  	this.offsetShift = -text.offset + startOffset;
  
  	// Start off in the proper state.
  	int state = Token.NULL;
  	switch (initialTokenType) {
  		case Token.COMMENT_MULTILINE:
  			state = MLC;
  			start = text.offset;
  			break;
  		default:
  			state = Token.NULL;
  	}
  
  	s = text;
  	try {
  		yyreset(zzReader);
  		yybegin(state);
  		return yylex();
  	} catch (IOException ioe) {
  		ioe.printStackTrace();
  		return new TokenImpl();
  	}
  
  }
  
  
  /**
   * Refills the input buffer.
   *
   * @return      <code>true</code> if EOF was reached, otherwise
   *              <code>false</code>.
   * @exception   IOException  if any I/O-Error occurs.
   */
  private boolean zzRefill() throws java.io.IOException {
  	//CORRECT METHOD
  	return zzCurrentPos>=s.offset+s.count;
  }
  
  
  /**
   * Resets the scanner to read from a new input stream.
   * Does not close the old reader.
   *
   * All internal variables are reset, the old input stream 
   * <b>cannot</b> be reused (internal buffer is discarded and lost).
   * Lexical state is set to <tt>YY_INITIAL</tt>.
   *
   * @param reader   the new input stream 
   */
  public final void yyreset(java.io.Reader reader) throws java.io.IOException {
  	//CORRECT METHOD
  	// 's' has been updated.
  	zzBuffer = s.array;
  	/*
  	 * We replaced the line below with the two below it because zzRefill
  	 * no longer "refills" the buffer (since the way we do it, it's always
  	 * "full" the first time through, since it points to the segment's
  	 * array).  So, we assign zzEndRead here.
  	 */
  	//zzStartRead = zzEndRead = s.offset;
  	zzStartRead = s.offset;
  	zzEndRead = zzStartRead + s.count - 1;
  	zzCurrentPos = zzMarkedPos = s.offset;
  	zzLexicalState = YYINITIAL;
  	zzReader = reader;
  	zzAtBOL  = true;
  	zzAtEOF  = false;
  }


%}

Letter				= [A-Za-z]
LetterOrUnderscore	= ({Letter}|[_])
Digit				= [0-9]
HexDigit			= {Digit}|[A-Fa-f]
OctalDigit			= [0-7]
Exponent			= [eE][+-]?{Digit}+

PreprocessorWord	= define|elif|else|endif|error|if|ifdef|ifndef|undef|version

Trigraph				= ("??="|"??("|"??)"|"??/"|"??'"|"??<"|"??>"|"??!"|"??-")

OctEscape1			= ([\\]{OctalDigit})
OctEscape2			= ([\\]{OctalDigit}{OctalDigit})
OctEscape3			= ([\\][0-3]{OctalDigit}{OctalDigit})
OctEscape				= ({OctEscape1}|{OctEscape2}|{OctEscape3})
HexEscape				= ([\\][xX]{HexDigit}{HexDigit})

AnyChrChr					= ([^\'\n\\])
Escape					= ([\\]([abfnrtv\'\"\?\\0]))
UnclosedCharLiteral			= ([\']({Escape}|{OctEscape}|{HexEscape}|{Trigraph}|{AnyChrChr}))
CharLiteral				= ({UnclosedCharLiteral}[\'])
ErrorUnclosedCharLiteral		= ([\'][^\'\n]*)
ErrorCharLiteral			= (([\'][\'])|{ErrorUnclosedCharLiteral}[\'])
AnyStrChr					= ([^\"\n\\])
FalseTrigraph				= (("?"(("?")*)[^\=\(\)\/\'\<\>\!\-\\\?\"\n])|("?"[\=\(\)\/\'\<\>\!\-]))
StringLiteral				= ([\"]((((("?")*)({Escape}|{OctEscape}|{HexEscape}|{Trigraph}))|{FalseTrigraph}|{AnyStrChr})*)(("?")*)[\"])
UnclosedStringLiteral		= ([\"]([\\].|[^\\\"])*[^\"]?)
ErrorStringLiteral			= ({UnclosedStringLiteral}[\"])


LineTerminator		= \n
WhiteSpace		= [ \t\f\r]

MLCBegin			= "/*"
MLCEnd			= "*/"
LineCommentBegin	= "//"

NonFloatSuffix		= (([uU][lL]?)|([lL][uU]?))
IntegerLiteral		= ({Digit}+{Exponent}?{NonFloatSuffix}?)
HexLiteral		= ("0"[xX]{HexDigit}+{NonFloatSuffix}?)
FloatLiteral		= ((({Digit}*[\.]{Digit}+)|({Digit}+[\.]{Digit}*)){Exponent}?[fFlL]?)
ErrorNumberFormat	= (({IntegerLiteral}|{HexLiteral}|{FloatLiteral}){NonSeparator}+)

NonSeparator		= ([^\t\f\r\n\ \(\)\{\}\[\]\;\,\.\=\>\<\!\~\?\:\+\-\*\/\&\|\^\%\"\']|"#")
Identifier		= ({LetterOrUnderscore}({LetterOrUnderscore}|{Digit}|[$])*)
ErrorIdentifier	= ({NonSeparator}+)


URLGenDelim				= ([:\/\?#\[\]@])
URLSubDelim				= ([\!\$&'\(\)\*\+,;=])
URLUnreserved			= ({LetterOrUnderscore}|{Digit}|[\-\.\~])
URLCharacter			= ({URLGenDelim}|{URLSubDelim}|{URLUnreserved}|[%])
URLCharacters			= ({URLCharacter}*)
URLEndCharacter			= ([\/\$]|{Letter}|{Digit})
URL						= (((https?|f(tp|ile))"://"|"www.")({URLCharacters}{URLEndCharacter})?)

PragmaWord                      = include

%state MLC
%state EOL_COMMENT

%%

<YYINITIAL> {

	/* Keywords */
	"break" |
	"case" |
	"const" |
	"continue" |
        "discard" |
	"do" |
	"else" |
	"for" |
	"goto" |
	"if" |
	"return" |
	"struct" |
	"switch" |
	"union" |
	"uniform" |
	"out" |
	"in" |
	"varying" |
	"while"					{ addToken(Token.RESERVED_WORD); }

	/* Data types. */
	"mat2"|
	"mat3"|
	"mat4"|
	"mat2x2"|
	"mat2x3"|
	"mat2x4"|
	"mat3x2"|
	"mat3x3"|
	"mat3x4"|
	"mat4x2"|
	"mat4x3"|
	"mat4x4"|
	"dmat2"|
	"dmat3"|
	"dmat4"|
	"dmat2x2"|
	"dmat2x3"|
	"dmat2x4"|
	"dmat3x2"|
	"dmat3x3"|
	"dmat3x4"|
	"dmat4x2"|
	"dmat4x3"|
	"dmat4x4"|
	"vec2"|
	"vec3"|
	"vec4"|
	"ivec2"|
	"ivec3"|
	"ivec4"|
	"bvec2"|
	"bvec3"|
	"bvec4"|
	"hvec2"|
	"hvec3"|
	"hvec4"|
	"dvec2"|
	"dvec3"|
	"dvec4"|
	"fvec2"|
	"fvec3"|
	"fvec4"|
	"sampler1D"|
	"sampler2D"|
	"sampler3D"|
	"samplerCube"|
	"sampler1DShadow"|
	"sampler2DShadow"|
	"float"|
	"int"|
	"void"|
	"bool"|
	"long"|
	"sampler2DRect"|
	"sampler3DRect"|
	"sampler2DRectShadow"|
	"double"				{ addToken(Token.DATA_TYPE); }

	/* Built-in structure data types */
	"gl_PointParameters" |
	"gl_MaterialParameters" |
	"gl_LightSourceParameters" |
	"gl_LightModelParameters" |
	"gl_LightModelProducts" |
	"gl_LightProducts" |
	"gl_FogParameters"		{ addToken(Token.DATA_TYPE); }
	
	/* Built-in angle and trigonometry functions */
        "radians" |
        "degress" |
	"sin" |
	"cos" |
	"tan" |
	"asin" |
	"acos" |
	"atan"				{ addToken(Token.FUNCTION); }

        /* Built-in exponential functions */
        "pow" |
        "exp" |
        "log" |
        "exp2" |
        "log2" |
        "sqrt" |
        "inversesqrt"			{ addToken(Token.FUNCTION); }
	
        /* Built-in common functions */
        "abs" |
        "sign" |
        "floor" |
        "ceil" |
        "fract" |
        "mod" |
        "min" |
        "max" |
	"clamp" |
        "mix" |
        "step" |
        "smoothstep"                    { addToken(Token.FUNCTION); }

        /* Built-in geometric functions */
        "length" |
        "distance" |
        "dot" |
        "cross" |
        "normalize" |
        "ftransform" |
        "faceforward" |
        "reflect" |
        "refract"                       { addToken(Token.FUNCTION); }

        /* Built-in matrix functions */
        "matrixCompMult" |
        "outerProduct" |
        "transpose"                     { addToken(Token.FUNCTION); }

        /* Built-in vector relational functions */
        "lessThan" |
        "lessThanEqual" |
        "greaterThan" |
        "greaterThanEqual" |
        "equal" |
        "notEqual" |
        "any" |
        "all" |
        "not"                           { addToken(Token.FUNCTION); }

	/* Built-in vertex shader special variables. */
	"gl_Position" |
	"gl_PointSize" |
	"gl_ClipVertex"				{ addToken(Token.RESERVED_WORD_2); }
	
	/* Built-in vertex shader attribures. */
	"gl_Color" |
	"gl_SecondaryColor" |
	"gl_Normal" |
	"gl_Vertex" |
	"gl_MultiTexCoord0" |
	"gl_MultiTexCoord1" |
	"gl_MultiTexCoord2" |
	"gl_MultiTexCoord3" |
	"gl_MultiTexCoord4" |
	"gl_MultiTexCoord5" |
	"gl_MultiTexCoord6" |
	"gl_MultiTexCoord7" |
	"gl_FragData" |
	"gl_FogCoord"				{ addToken(Token.RESERVED_WORD_2); }

	/* Built-in vertex shader output variables. */	
	"gl_FrontColor" |
	"gl_BackColor" |
	"gl_FrontSecondaryColor" |
	"gl_BackSecondaryColor" |
	"gl_TexCoord" |
	"gl_FogFragCoord"				{ addToken(Token.RESERVED_WORD_2); }
	
	/* Built-in fragment shader special variables. */
	"gl_FragCoord" |
	"gl_FrontFacing" |
	"gl_FragColor" |
	"gl_FragData" |
	"gl_FragDepth"					{ addToken(Token.RESERVED_WORD_2); }
	
	/* Built-in fragment shader attributes. */
	"gl_ClipDistance" |
	"gl_PointCoord" |
	"gl_PrimitiveID" |
	"gl_SampleID" |
	"gl_SamplePosition" |
	"gl_SampleMaskIn" |
	"gl_Layer" |
	"gl_ViewportIndex" |
	"gl_SampleMask"					{ addToken(Token.RESERVED_WORD_2); }
	
	/* Built-in uniforms */
	"gl_DepthRange" |
	"gl_NumSamples" |
	"gl_ModelViewMatrix" |
	"gl_ProjectionMatrix" |
	"gl_ModelViewProjectionMatrix" |
	"gl_TextureMatrix" |
	"gl_NormalMatrix" |
	"gl_ModelViewMatrixInverse" |
	"gl_ProjectionMatrixInverse" |
	"gl_ModelViewProjectionMatrixInverse" |
	"gl_TextureMatrixInverse" |
	"gl_ModelViewMatrixTranspose" |
	"gl_ProjectionMatrixTranspose" |
	"gl_ModelViewProjectionMatrixTranspose" |
	"gl_TextureMatrixTranspose" |
	"gl_ModelViewMatrixInverseTranspose" |
	"gl_ProjectionMatrixInverseTranspose" |
	"gl_ModelViewProjectionMatrixInverseTranspose" |
	"gl_TextureMatrixInverseTranspose" |
	"gl_NormalScale" |
	"gl_ClipPlane" |
	"gl_Point" |
	"gl_FrontMaterial" |
	"gl_BackMaterial" |
	"gl_LightSource" |
	"gl_LightModel" |
	"gl_FrontLightModelProduct" |
	"gl_BackLightModelProduct" |
	"gl_FrontLightProduct" |
	"gl_BackLightProduct" |
	"gl_TextureEnvColor" |
	"gl_EyePlaneS" |
	"gl_EyePlaneT" |
	"gl_EyePlaneR" |
	"gl_EyePlaneQ" |
	"gl_ObjectPlaneS" |
	"gl_ObjectPlaneT" |
	"gl_ObjectPlaneR" |
	"gl_ObjectPlaneQ" |
	"gl_Fog"						{ addToken(Token.RESERVED_WORD_2); }
	
	{LineTerminator}				{ addNullToken(); return firstToken; }

	{Identifier}					{ addToken(Token.IDENTIFIER); }

	{WhiteSpace}+					{ addToken(Token.WHITESPACE); }

	/* Preprocessor directives */
	"#"{WhiteSpace}*{PreprocessorWord} |
        "#"{WhiteSpace}*"pragma"{WhiteSpace}*{PragmaWord}      { addToken(Token.PREPROCESSOR); }

	/* String/Character Literals. */
	{CharLiteral}					{ addToken(Token.LITERAL_CHAR); }
	{UnclosedCharLiteral}			{ addToken(Token.ERROR_CHAR); /*addNullToken(); return firstToken;*/ }
	{ErrorUnclosedCharLiteral}		{ addToken(Token.ERROR_CHAR); addNullToken(); return firstToken; }
	{ErrorCharLiteral}				{ addToken(Token.ERROR_CHAR); }
	{StringLiteral}				{ addToken(Token.LITERAL_STRING_DOUBLE_QUOTE); }
	{UnclosedStringLiteral}			{ addToken(Token.ERROR_STRING_DOUBLE); addNullToken(); return firstToken; }
	{ErrorStringLiteral}			{ addToken(Token.ERROR_STRING_DOUBLE); }

	/* Comment Literals. */
	{MLCBegin}					{ start = zzMarkedPos-2; yybegin(MLC); }
	{LineCommentBegin}			{ start = zzMarkedPos-2; yybegin(EOL_COMMENT); }

	/* Separators. */
	"(" |
	")" |
	"[" |
	"]" |
	"{" |
	"}"							{ addToken(Token.SEPARATOR); }

	/* Operators. */
	{Trigraph} |
	"=" |
	"+" |
	"-" |
	"*" |
	"/" |
	"%" |
	"~" |
	"<" |
	">" |
	"<<" |
	">>" |
	"==" |
	"+=" |
	"-=" |
	"*=" |
	"/=" |
	"%=" |
	">>=" |
	"<<=" |
	"^" |
	"&" |
	"&&" |
	"|" |
	"||" |
	"?" |
	":" |
	"," |
	"!" |
	"++" |
	"--" |
	"." |
	","							{ addToken(Token.OPERATOR); }

	/* Numbers */
	{IntegerLiteral}				{ addToken(Token.LITERAL_NUMBER_DECIMAL_INT); }
	{HexLiteral}					{ addToken(Token.LITERAL_NUMBER_HEXADECIMAL); }
	{FloatLiteral}					{ addToken(Token.LITERAL_NUMBER_FLOAT); }
	{ErrorNumberFormat}				{ addToken(Token.ERROR_NUMBER_FORMAT); }

	/* Some lines will end in '\' to wrap an expression. */
	"\\"							{ addToken(Token.IDENTIFIER); }

	{ErrorIdentifier}				{ addToken(Token.ERROR_IDENTIFIER); }

        /* Other punctuation, we'll highlight it as "identifiers." */
	";"							{ addToken(Token.IDENTIFIER); }

	/* Ended with a line not in a string or comment. */
	<<EOF>>						{ addNullToken(); return firstToken; }

	/* Catch any other (unhandled) characters and flag them as bad. */
	.							{ addToken(Token.ERROR_IDENTIFIER); }

}

<MLC> {

	[^hwf\n\*]+					{}
	{URL}						{ int temp=zzStartRead; addToken(start,zzStartRead-1, Token.COMMENT_MULTILINE); addHyperlinkToken(temp,zzMarkedPos-1, Token.COMMENT_MULTILINE); start = zzMarkedPos; }
	[hwf]						{}

	\n							{ addToken(start,zzStartRead-1, Token.COMMENT_MULTILINE); return firstToken; }
	{MLCEnd}						{ yybegin(YYINITIAL); addToken(start,zzStartRead+1, Token.COMMENT_MULTILINE); }
	\*							{}
	<<EOF>>						{ addToken(start,zzStartRead-1, Token.COMMENT_MULTILINE); return firstToken; }

}


<EOL_COMMENT> {
	[^hwf\n]+				{}
	{URL}					{ int temp=zzStartRead; addToken(start,zzStartRead-1, Token.COMMENT_EOL); addHyperlinkToken(temp,zzMarkedPos-1, Token.COMMENT_EOL); start = zzMarkedPos; }
	[hwf]					{}
	\n						{ addToken(start,zzStartRead-1, Token.COMMENT_EOL); addNullToken(); return firstToken; }
	<<EOF>>					{ addToken(start,zzStartRead-1, Token.COMMENT_EOL); addNullToken(); return firstToken; }
}
